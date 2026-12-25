package com.smarthiscores;

import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Player;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.WidgetUtil;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.hiscore.HiscoreClient;
import net.runelite.client.hiscore.HiscoreEndpoint;
import net.runelite.client.hiscore.HiscoreResult;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.Skill;
import net.runelite.client.menus.MenuManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.util.Text;

@Slf4j
@PluginDescriptor(
	name = "Smart Hiscores",
	description = "Native-style Hiscores with RuneProfile real drop profit, Combat Achievements (X/655), Collection Log, Radar Chart, and live tracking",
	tags = { "hiscores", "raids", "bosses", "radar", "runeprofile", "clog", "ca", "pvm" }
)
public class SmartHiscoresPlugin extends Plugin
{
	private static final String MENU_LOOKUP = "Smart Lookup";

	@Inject
	private Client client;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private MenuManager menuManager;

	@Inject
	private HiscoreClient hiscoreClient;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ItemManager itemManager;

	@Inject
	private RuneProfileClient runeProfileClient;

	@Inject
	private WiseOldManClient wiseOldManClient;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private SmartHiscoresConfig config;

	private final LiveSessionTracker liveTracker = new LiveSessionTracker();
	private SmartHiscoresPanel panel;
	private NavigationButton navButton;
	private boolean selfLoadedThisSession = false;

	@Provides
	SmartHiscoresConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SmartHiscoresConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new SmartHiscoresPanel(
			config,
			liveTracker,
			spriteManager,
			itemManager,
			this::lookupPlayer,
			this::getLocalPlayerName
		);

		navButton = NavigationButton.builder()
			.tooltip("Smart Hiscores")
			.icon(createPluginIcon())
			.priority(5)
			.panel(panel)
			.build();

		clientToolbar.addNavigation(navButton);

		if (config.playerOption())
		{
			menuManager.addPlayerMenuItem(MENU_LOOKUP);
		}

		if (client.getGameState() == GameState.LOGGED_IN && config.autoLoadSelfOnLogin())
		{
			loadSelfAccount();
		}
	}

	@Override
	protected void shutDown()
	{
		if (navButton != null)
		{
			clientToolbar.removeNavigation(navButton);
			navButton = null;
		}
		menuManager.removePlayerMenuItem(MENU_LOOKUP);
		liveTracker.reset();
		selfLoadedThisSession = false;
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (!"smarthiscores".equals(event.getGroup()))
		{
			return;
		}
		if ("playerOption".equals(event.getKey()))
		{
			if (config.playerOption())
			{
				menuManager.addPlayerMenuItem(MENU_LOOKUP);
			}
			else
			{
				menuManager.removePlayerMenuItem(MENU_LOOKUP);
			}
		}
		if (("enableRuneProfileApi".equals(event.getKey()) || "enableWiseOldManApi".equals(event.getKey())) && panel != null)
		{
			panel.refreshCurrentLookup();
		}
		else if (panel != null)
		{
			panel.refreshLiveIfViewingSelf();
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			liveTracker.reset();
			selfLoadedThisSession = false;
		}
		else if (event.getGameState() == GameState.LOGGED_IN && !selfLoadedThisSession && config.autoLoadSelfOnLogin())
		{
			executor.execute(this::loadSelfAccount);
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (event.getSkill() == null)
		{
			return;
		}
		liveTracker.onStatChanged(event.getSkill().getName(), event.getLevel(), event.getXp());
		if (panel != null)
		{
			panel.refreshLiveIfViewingSelf();
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}
		if (liveTracker.onChatMessage(event.getMessage()) && panel != null)
		{
			panel.refreshLiveIfViewingSelf();
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (!config.playerOption())
		{
			return;
		}

		int componentId = event.getActionParam1();
		int groupId = WidgetUtil.componentToInterface(componentId);
		String option = event.getOption();
		String target = event.getTarget();

		if (target == null || target.isEmpty())
		{
			return;
		}

		boolean isSocialInterface =
			groupId == InterfaceID.FRIENDS
			|| groupId == InterfaceID.IGNORE
			|| groupId == InterfaceID.CHATCHANNEL_CURRENT
			|| groupId == InterfaceID.CLANS_SIDEPANEL
			|| groupId == InterfaceID.CLANS_GUEST_SIDEPANEL
			|| groupId == InterfaceID.CLANS_MEMBERS
			|| groupId == InterfaceID.CHATBOX
			|| groupId == InterfaceID.PM_CHAT;

		if (!isSocialInterface)
		{
			return;
		}

		// Attach once on a standard player action option so we don't spam duplicates
		boolean isAnchorOption =
			option.equals("Message")
			|| option.equals("Add ignore")
			|| option.equals("Remove ignore")
			|| option.equals("Add friend")
			|| option.equals("Remove friend")
			|| option.equals("Kick");

		if (!isAnchorOption)
		{
			return;
		}

		// Avoid adding duplicate Smart Lookup entries for the same menu
		for (MenuEntry existing : client.getMenu().getMenuEntries())
		{
			if (MENU_LOOKUP.equals(existing.getOption()))
			{
				return;
			}
		}

		String cleanName = sanitizeTargetName(target);
		if (cleanName.isEmpty())
		{
			return;
		}

		client.getMenu().createMenuEntry(-2)
			.setOption(MENU_LOOKUP)
			.setTarget(target)
			.setType(MenuAction.RUNELITE)
			.onClick(e -> openAndLookup(cleanName));
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (!MENU_LOOKUP.equals(event.getMenuOption()))
		{
			return;
		}
		// Only handle 3D player menu clicks here (social widget entries use onClick above)
		if (event.getMenuAction() == MenuAction.RUNELITE)
		{
			return;
		}
		String cleanName = sanitizeTargetName(event.getMenuTarget());
		if (!cleanName.isEmpty())
		{
			openAndLookup(cleanName);
		}
	}

	private void openAndLookup(String cleanName)
	{
		if (panel != null && navButton != null)
		{
			SwingUtilities.invokeLater(() -> {
				clientToolbar.openPanel(navButton);
				panel.triggerLookup(cleanName);
			});
		}
	}

	private static String sanitizeTargetName(String rawTarget)
	{
		if (rawTarget == null)
		{
			return "";
		}
		String stripped = Text.removeTags(rawTarget);
		int parenIdx = stripped.indexOf(" (");
		if (parenIdx > 0)
		{
			stripped = stripped.substring(0, parenIdx);
		}
		return Text.toJagexName(stripped).trim();
	}

	private void loadSelfAccount()
	{
		String localName = getLocalPlayerName();
		if (localName == null || localName.isEmpty())
		{
			return;
		}
		selfLoadedThisSession = true;
		lookupPlayer(localName, HiscoreEndpoint.NORMAL);
	}

	private String getLocalPlayerName()
	{
		Player local = client.getLocalPlayer();
		if (local == null || local.getName() == null)
		{
			return null;
		}
		return local.getName().replace('\u00A0', ' ').trim();
	}

	private void lookupPlayer(String username, HiscoreEndpoint requestedEndpoint)
	{
		HiscoreEndpoint initialEndpoint = (requestedEndpoint == HiscoreEndpoint.DEADMAN)
			? HiscoreEndpoint.DEADMAN
			: HiscoreEndpoint.NORMAL;

		hiscoreClient.lookupAsync(username, initialEndpoint).whenComplete((result, err) -> {
			if (err != null)
			{
				log.debug("Failed to look up Smart Hiscores for {}", username, err);
				panel.setStatus("Error loading Hiscores for " + username);
				return;
			}
			if (result == null)
			{
				panel.setStatus("Player not found: " + username);
				return;
			}

			String localName = getLocalPlayerName();
			if (localName != null && localName.equalsIgnoreCase(username))
			{
				panel.setSelfResult(result);
			}

			// Display immediately so lookup NEVER hangs
			panel.displayResult(username, result, initialEndpoint);

			// Non-blocking auto-detection of UIM / HCIM / Ironman using OkHttp threadpool (no deadlock!)
			if (initialEndpoint == HiscoreEndpoint.NORMAL)
			{
				detectAccountTypeAsync(username, result);
			}

			if (config.enableRuneProfileApi())
			{
				runeProfileClient.fetchProfileAsync(username)
					.thenAccept(rpData -> panel.displayRuneProfile(username, rpData));
			}
			else
			{
				panel.displayRuneProfile(username, null);
			}

			if (config.enableWiseOldManApi())
			{
				wiseOldManClient.fetchPlayerProgressive(username, wom -> panel.displayWiseOldMan(username, wom));
			}
			else
			{
				panel.displayWiseOldMan(username, null);
			}
		});
	}

	/**
	 * Non-blocking account type detection via HiscoreClient.lookupAsync (OkHttp threadpool).
	 */
	private void detectAccountTypeAsync(String username, HiscoreResult normalResult)
	{
		long normalXp = getOverallXp(normalResult);
		if (normalXp <= 0)
		{
			panel.setDetectedEndpoint(HiscoreEndpoint.NORMAL);
			return;
		}

		CompletableFuture<HiscoreResult> uimF = safeLookupAsync(username, HiscoreEndpoint.ULTIMATE_IRONMAN);
		CompletableFuture<HiscoreResult> hcimF = safeLookupAsync(username, HiscoreEndpoint.HARDCORE_IRONMAN);
		CompletableFuture<HiscoreResult> imF = safeLookupAsync(username, HiscoreEndpoint.IRONMAN);

		CompletableFuture.allOf(uimF, hcimF, imF).thenRun(() -> {
			HiscoreResult uim = uimF.join();
			if (uim != null && getOverallXp(uim) == normalXp)
			{
				panel.setDetectedEndpoint(HiscoreEndpoint.ULTIMATE_IRONMAN);
				panel.displayResult(username, uim, HiscoreEndpoint.ULTIMATE_IRONMAN);
				return;
			}
			HiscoreResult hcim = hcimF.join();
			if (hcim != null && getOverallXp(hcim) == normalXp)
			{
				panel.setDetectedEndpoint(HiscoreEndpoint.HARDCORE_IRONMAN);
				panel.displayResult(username, hcim, HiscoreEndpoint.HARDCORE_IRONMAN);
				return;
			}
			HiscoreResult im = imF.join();
			if (im != null && getOverallXp(im) == normalXp)
			{
				panel.setDetectedEndpoint(HiscoreEndpoint.IRONMAN);
				panel.displayResult(username, im, HiscoreEndpoint.IRONMAN);
				return;
			}
			panel.setDetectedEndpoint(HiscoreEndpoint.NORMAL);
		});
	}

	private CompletableFuture<HiscoreResult> safeLookupAsync(String username, HiscoreEndpoint endpoint)
	{
		return hiscoreClient.lookupAsync(username, endpoint)
			.exceptionally(ex -> null);
	}

	private static long getOverallXp(HiscoreResult result)
	{
		if (result == null)
		{
			return -1L;
		}
		Skill overall = result.getSkill(HiscoreSkill.OVERALL);
		return (overall != null) ? overall.getExperience() : -1L;
	}

	/**
	 * Draws a crisp 16x16 Golden Hiscores Trophy with an Eye of Newt ("inspect/lookup")
	 * emblem embedded in the center of the cup.
	 */
	private static BufferedImage createPluginIcon()
	{
		BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = img.createGraphics();
		try
		{
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

			Color outline = new Color(36, 22, 6);
			Color goldDark = new Color(184, 126, 20);
			Color goldMid = new Color(238, 184, 48);
			Color goldLight = new Color(255, 224, 102);

			// Trophy handles (left & right)
			g2.setColor(goldDark);
			g2.drawRect(1, 3, 2, 4);
			g2.drawRect(12, 3, 2, 4);
			g2.setColor(goldMid);
			g2.drawLine(1, 3, 1, 6);
			g2.drawLine(14, 3, 14, 6);

			// Trophy cup body
			g2.setColor(outline);
			g2.fillRect(3, 1, 10, 9);
			g2.setColor(goldDark);
			g2.fillRect(4, 2, 8, 7);
			g2.setColor(goldMid);
			g2.fillRect(4, 2, 7, 6);
			g2.setColor(goldLight);
			g2.fillRect(4, 2, 8, 1);

			// Tapered bottom of cup
			g2.setColor(outline);
			g2.fillRect(5, 10, 6, 1);
			g2.setColor(goldDark);
			g2.fillRect(6, 10, 4, 1);

			// Trophy stem
			g2.setColor(outline);
			g2.fillRect(6, 11, 4, 2);
			g2.setColor(goldMid);
			g2.fillRect(7, 11, 2, 2);

			// Trophy base
			g2.setColor(outline);
			g2.fillRect(4, 13, 8, 3);
			g2.setColor(goldDark);
			g2.fillRect(5, 14, 6, 1);
			g2.setColor(goldLight);
			g2.fillRect(5, 13, 6, 1);

			// Eye of Newt emblem centered on the trophy cup (x: 4..11, y: 3..8)
			g2.setColor(new Color(20, 20, 24));
			g2.fillRect(5, 3, 6, 5);
			g2.fillRect(4, 4, 8, 3);

			// Eye sclera (off-white / pale yellow like Eye of Newt)
			g2.setColor(new Color(245, 244, 228));
			g2.fillRect(5, 4, 6, 3);

			// Eye of Newt emerald/amber iris
			g2.setColor(new Color(56, 214, 118));
			g2.fillRect(6, 4, 4, 3);

			// Vertical slit pupil
			g2.setColor(new Color(18, 18, 22));
			g2.fillRect(7, 4, 2, 3);

			// Specular highlight dot
			g2.setColor(Color.WHITE);
			g2.fillRect(7, 4, 1, 1);
		}
		finally
		{
			g2.dispose();
		}
		return img;
	}
}
