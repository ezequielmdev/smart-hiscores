package com.smarthiscores;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import net.runelite.api.Client;
import net.runelite.api.FriendContainer;
import net.runelite.api.FriendsChatManager;
import net.runelite.api.GameState;
import net.runelite.api.Ignore;
import net.runelite.api.Nameable;
import net.runelite.api.NameableContainer;
import net.runelite.api.Player;
import net.runelite.api.WorldView;
import net.runelite.api.clan.ClanChannel;
import net.runelite.api.clan.ClanChannelMember;
import net.runelite.api.clan.ClanMember;
import net.runelite.api.clan.ClanSettings;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.util.Text;

/**
 * Inline username autocompleter for the Smart Hiscores search bar.
 * Autocompletes from nearby players, friends, clan (online + offline),
 * guest clan, friends chat (CC), ignore list, and recent searches —
 * highlighting the suggested suffix inline.
 */
public class NameAutocompleter extends KeyAdapter
{
	private static final long REFRESH_COOLDOWN_MS = 2_000L;

	private final Client client;
	private final ClientThread clientThread;

	private final Set<String> nearbyPlayers = ConcurrentHashMap.newKeySet();
	private final Set<String> socialPlayers = ConcurrentHashMap.newKeySet();
	private final Set<String> recentSearches = Collections.synchronizedSet(new LinkedHashSet<>());
	private volatile long lastRefreshMs = 0L;

	public NameAutocompleter(Client client, ClientThread clientThread)
	{
		this.client = client;
		this.clientThread = clientThread;
	}

	public void onPlayerSpawned(Player player)
	{
		String name = cleanName(player != null ? player.getName() : null);
		if (!name.isEmpty())
		{
			nearbyPlayers.add(name);
		}
	}

	public void onPlayerDespawned(Player player)
	{
		String name = cleanName(player != null ? player.getName() : null);
		if (!name.isEmpty())
		{
			nearbyPlayers.remove(name);
		}
	}

	public void addRecentSearch(String username)
	{
		String name = cleanName(username);
		if (!name.isEmpty())
		{
			recentSearches.add(name);
		}
	}

	public void clearSession()
	{
		nearbyPlayers.clear();
		socialPlayers.clear();
		lastRefreshMs = 0L;
	}

	/**
	 * Safely refreshes friends, ignore, clan, guest clan, CC, and current nearby players
	 * on the client thread.
	 */
	public void refreshSocialLists()
	{
		refreshSocialLists(null);
	}

	private void refreshSocialLists(JTextComponent pendingField)
	{
		lastRefreshMs = System.currentTimeMillis();
		clientThread.invokeLater(() -> {
			if (client.getGameState() != GameState.LOGGED_IN)
			{
				return;
			}

			Set<String> freshSocial = new LinkedHashSet<>();

			FriendContainer friends = client.getFriendContainer();
			if (friends != null)
			{
				for (Nameable f : friends.getMembers())
				{
					addIfValid(freshSocial, f.getName());
				}
			}

			ClanChannel clan = client.getClanChannel();
			if (clan != null)
			{
				for (ClanChannelMember m : clan.getMembers())
				{
					addIfValid(freshSocial, m.getName());
				}
			}

			ClanSettings clanSettings = client.getClanSettings();
			if (clanSettings != null)
			{
				for (ClanMember m : clanSettings.getMembers())
				{
					addIfValid(freshSocial, m.getName());
				}
			}

			ClanChannel guestClan = client.getGuestClanChannel();
			if (guestClan != null)
			{
				for (ClanChannelMember m : guestClan.getMembers())
				{
					addIfValid(freshSocial, m.getName());
				}
			}

			ClanSettings guestClanSettings = client.getGuestClanSettings();
			if (guestClanSettings != null)
			{
				for (ClanMember m : guestClanSettings.getMembers())
				{
					addIfValid(freshSocial, m.getName());
				}
			}

			FriendsChatManager cc = client.getFriendsChatManager();
			if (cc != null)
			{
				for (Nameable m : cc.getMembers())
				{
					addIfValid(freshSocial, m.getName());
				}
			}

			NameableContainer<Ignore> ignores = client.getIgnoreContainer();
			if (ignores != null)
			{
				for (Nameable ig : ignores.getMembers())
				{
					addIfValid(freshSocial, ig.getName());
				}
			}

			socialPlayers.clear();
			socialPlayers.addAll(freshSocial);

			WorldView wv = client.getTopLevelWorldView();
			if (wv != null)
			{
				Set<String> freshNearby = new LinkedHashSet<>();
				for (Player p : wv.players())
				{
					if (p != null)
					{
						addIfValid(freshNearby, p.getName());
					}
				}
				nearbyPlayers.clear();
				nearbyPlayers.addAll(freshNearby);
			}

			if (pendingField != null)
			{
				SwingUtilities.invokeLater(() -> applyAutocomplete(pendingField));
			}
		});
	}

	@Override
	public void keyTyped(KeyEvent e)
	{
		if (e.isControlDown() || e.isAltDown() || e.isMetaDown())
		{
			return;
		}
		char ch = e.getKeyChar();
		if (ch == KeyEvent.CHAR_UNDEFINED || Character.isISOControl(ch))
		{
			return;
		}
		if (!(e.getSource() instanceof JTextComponent))
		{
			return;
		}
		JTextComponent field = (JTextComponent) e.getSource();

		// Lazily refresh social/nearby lists if stale (IconTextField doesn't forward focus listeners)
		if (System.currentTimeMillis() - lastRefreshMs > REFRESH_COOLDOWN_MS)
		{
			refreshSocialLists(field);
		}

		// Run right after Swing's JTextComponent inserts the typed character
		SwingUtilities.invokeLater(() -> applyAutocomplete(field));
	}

	private void applyAutocomplete(JTextComponent field)
	{
		String text = field.getText();
		if (text == null || text.isEmpty())
		{
			return;
		}
		// Skip if there is already an active selection or the caret is not at the end
		if (field.getSelectionStart() != field.getSelectionEnd()
			|| field.getCaretPosition() != text.length())
		{
			return;
		}

		String match = findBestMatch(text);
		if (match == null || match.equalsIgnoreCase(text) || match.length() <= text.length())
		{
			return;
		}

		// Preserve what the user typed, append the remaining characters highlighted inline
		String completed = text + match.substring(text.length());
		field.setText(completed);
		field.setSelectionStart(text.length());
		field.setSelectionEnd(completed.length());
	}

	private String findBestMatch(String prefix)
	{
		String normPrefix = normalizeForMatch(prefix);
		if (normPrefix.isEmpty())
		{
			return null;
		}

		// Priority order: 1) Nearby players, 2) Friends/Clan/CC/Ignore, 3) Recent searches
		String match = searchCollection(nearbyPlayers, normPrefix);
		if (match != null)
		{
			return match;
		}
		match = searchCollection(socialPlayers, normPrefix);
		if (match != null)
		{
			return match;
		}
		List<String> recentCopy;
		synchronized (recentSearches)
		{
			recentCopy = new ArrayList<>(recentSearches);
		}
		return searchCollection(recentCopy, normPrefix);
	}

	private static String searchCollection(Iterable<String> names, String normPrefix)
	{
		String best = null;
		for (String name : names)
		{
			String normName = normalizeForMatch(name);
			if (normName.startsWith(normPrefix) && normName.length() > normPrefix.length())
			{
				if (best == null || name.compareToIgnoreCase(best) < 0)
				{
					best = name;
				}
			}
		}
		return best;
	}

	private static void addIfValid(Set<String> target, String raw)
	{
		String clean = cleanName(raw);
		if (!clean.isEmpty())
		{
			target.add(clean);
		}
	}

	private static String cleanName(String raw)
	{
		if (raw == null)
		{
			return "";
		}
		return Text.toJagexName(Text.removeTags(raw)).trim();
	}

	private static String normalizeForMatch(String s)
	{
		return s.toLowerCase(Locale.ROOT)
			.replace('_', ' ')
			.replace('-', ' ')
			.replace('\u00A0', ' ');
	}
}
