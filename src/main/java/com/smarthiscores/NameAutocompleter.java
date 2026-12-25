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
import net.runelite.api.clan.ClanID;
import net.runelite.api.clan.ClanMember;
import net.runelite.api.clan.ClanSettings;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.util.Text;

/**
 * Inline username autocompleter for the Smart Hiscores search bar.
 * Follows the native RuneLite Hiscores priority order:
 * 1) Recent searches (last 25)
 * 2) Friends list
 * 3) Friends Chat (CC)
 * 4) Clan (main, GIM, guest)
 * 5) Nearby players
 * 6) Ignore list
 */
public class NameAutocompleter extends KeyAdapter
{
	private static final long REFRESH_COOLDOWN_MS = 2_000L;
	private static final int MAX_RECENT_SEARCHES = 25;

	private final Client client;
	private final ClientThread clientThread;

	private final Set<String> recentSearches = Collections.synchronizedSet(new LinkedHashSet<>());
	private volatile List<String> friendsList = Collections.emptyList();
	private volatile List<String> ccList = Collections.emptyList();
	private volatile List<String> clanList = Collections.emptyList();
	private final Set<String> nearbyPlayers = ConcurrentHashMap.newKeySet();
	private volatile List<String> ignoreList = Collections.emptyList();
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
		if (name.isEmpty())
		{
			return;
		}
		synchronized (recentSearches)
		{
			recentSearches.remove(name);
			recentSearches.add(name);
			while (recentSearches.size() > MAX_RECENT_SEARCHES)
			{
				String oldest = recentSearches.iterator().next();
				recentSearches.remove(oldest);
			}
		}
	}

	public void clearSession()
	{
		friendsList = Collections.emptyList();
		ccList = Collections.emptyList();
		clanList = Collections.emptyList();
		nearbyPlayers.clear();
		ignoreList = Collections.emptyList();
		lastRefreshMs = 0L;
	}

	/**
	 * Safely refreshes friends, CC, clan (main/GIM/guest), nearby players, and ignore list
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

			// 1. Friends list
			Set<String> freshFriends = new LinkedHashSet<>();
			FriendContainer friends = client.getFriendContainer();
			if (friends != null)
			{
				for (Nameable f : friends.getMembers())
				{
					addIfValid(freshFriends, f.getName());
				}
			}
			friendsList = new ArrayList<>(freshFriends);

			// 2. Friends Chat (CC)
			Set<String> freshCc = new LinkedHashSet<>();
			FriendsChatManager cc = client.getFriendsChatManager();
			if (cc != null)
			{
				for (Nameable m : cc.getMembers())
				{
					addIfValid(freshCc, m.getName());
				}
			}
			ccList = new ArrayList<>(freshCc);

			// 3. Clan (Main, Group Ironman, Guest — settings + online channels)
			Set<String> freshClan = new LinkedHashSet<>();
			ClanSettings[] settingsList = {
				client.getClanSettings(ClanID.CLAN),
				client.getClanSettings(ClanID.GROUP_IRONMAN),
				client.getGuestClanSettings()
			};
			for (ClanSettings cs : settingsList)
			{
				if (cs != null)
				{
					for (ClanMember m : cs.getMembers())
					{
						addIfValid(freshClan, m.getName());
					}
				}
			}
			ClanChannel clan = client.getClanChannel();
			if (clan != null)
			{
				for (ClanChannelMember m : clan.getMembers())
				{
					addIfValid(freshClan, m.getName());
				}
			}
			ClanChannel guestClan = client.getGuestClanChannel();
			if (guestClan != null)
			{
				for (ClanChannelMember m : guestClan.getMembers())
				{
					addIfValid(freshClan, m.getName());
				}
			}
			clanList = new ArrayList<>(freshClan);

			// 4. Nearby players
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

			// 5. Ignore list
			Set<String> freshIgnore = new LinkedHashSet<>();
			NameableContainer<Ignore> ignores = client.getIgnoreContainer();
			if (ignores != null)
			{
				for (Nameable ig : ignores.getMembers())
				{
					addIfValid(freshIgnore, ig.getName());
				}
			}
			ignoreList = new ArrayList<>(freshIgnore);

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

		if (System.currentTimeMillis() - lastRefreshMs > REFRESH_COOLDOWN_MS)
		{
			refreshSocialLists(field);
		}

		SwingUtilities.invokeLater(() -> applyAutocomplete(field));
	}

	private void applyAutocomplete(JTextComponent field)
	{
		String text = field.getText();
		if (text == null || text.isEmpty())
		{
			return;
		}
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

		// 1) Recent searches (newest first)
		List<String> recentCopy;
		synchronized (recentSearches)
		{
			recentCopy = new ArrayList<>(recentSearches);
		}
		Collections.reverse(recentCopy);
		String match = findFirstMatch(recentCopy, normPrefix);
		if (match != null)
		{
			return match;
		}

		// 2) Friends list
		match = findFirstMatch(friendsList, normPrefix);
		if (match != null)
		{
			return match;
		}

		// 3) Friends Chat (CC)
		match = findFirstMatch(ccList, normPrefix);
		if (match != null)
		{
			return match;
		}

		// 4) Clan (main, GIM, guest)
		match = findFirstMatch(clanList, normPrefix);
		if (match != null)
		{
			return match;
		}

		// 5) Nearby players
		match = findFirstMatch(nearbyPlayers, normPrefix);
		if (match != null)
		{
			return match;
		}

		// 6) Ignore list
		return findFirstMatch(ignoreList, normPrefix);
	}

	/**
	 * Resolves the exact in-game capitalization of a player name if known from
	 * friends, CC, clan, nearby players, or ignore list.
	 */
	public String findExactCaseName(String username)
	{
		String normTarget = normalizeForMatch(cleanName(username));
		if (normTarget.isEmpty())
		{
			return null;
		}
		String found = findExactIn(friendsList, normTarget);
		if (found != null)
		{
			return found;
		}
		found = findExactIn(ccList, normTarget);
		if (found != null)
		{
			return found;
		}
		found = findExactIn(clanList, normTarget);
		if (found != null)
		{
			return found;
		}
		found = findExactIn(nearbyPlayers, normTarget);
		if (found != null)
		{
			return found;
		}
		return findExactIn(ignoreList, normTarget);
	}

	private static String findExactIn(Iterable<String> names, String normTarget)
	{
		for (String candidate : names)
		{
			if (normalizeForMatch(candidate).equals(normTarget))
			{
				return candidate;
			}
		}
		return null;
	}

	private static String findFirstMatch(Iterable<String> names, String normPrefix)
	{
		for (String name : names)
		{
			String normName = normalizeForMatch(name);
			if (normName.startsWith(normPrefix) && normName.length() > normPrefix.length())
			{
				return name;
			}
		}
		return null;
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
