package com.smarthiscores;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.api.Experience;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.hiscore.HiscoreEndpoint;
import net.runelite.client.hiscore.HiscoreResult;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;
import net.runelite.client.hiscore.Skill;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.LinkBrowser;
import net.runelite.client.util.QuantityFormatter;

public class SmartHiscoresPanel extends PluginPanel
{
	private static final Color PROFIT_GOLD = new Color(255, 209, 82);
	private static final Color VERIFIED_GREEN = new Color(80, 225, 120);
	private static final Color LOSS_RED = new Color(255, 100, 100);

	private static final String[] SKILL_ORDER = {
		"ATTACK", "HITPOINTS", "MINING",
		"STRENGTH", "AGILITY", "SMITHING",
		"DEFENCE", "HERBLORE", "FISHING",
		"RANGED", "THIEVING", "COOKING",
		"PRAYER", "CRAFTING", "FIREMAKING",
		"MAGIC", "FLETCHING", "WOODCUTTING",
		"RUNECRAFT", "SLAYER", "FARMING",
		"CONSTRUCTION", "HUNTER", "SAILING"
	};

	private final SmartHiscoresConfig config;
	private final LiveSessionTracker liveTracker;
	private final NameAutocompleter autocompleter;
	private final SpriteManager spriteManager;
	private final ItemManager itemManager;
	private final BiConsumer<String, HiscoreEndpoint> lookupAction;
	private final Supplier<String> localPlayerNameSupplier;

	private final Map<String, ImageIcon> iconCache = new ConcurrentHashMap<>();

	private final ScrollablePanel contentPanel = new ScrollablePanel();
	private final IconTextField searchBar = new IconTextField();
	private final JComboBox<EndpointItem> endpointBox = new JComboBox<>();
	private final JLabel statusLabel = new JLabel("Search a player or click 'Me'");

	// Summary card
	private final JPanel summaryCard = new JPanel();
	private final JLabel countryFlagLabel = new JLabel();
	private final JLabel playerNameLabel = new JLabel("-");
	private final JLabel combatLevelLabel = new JLabel("");
	private final JLabel caIconLabel = new JLabel();
	private final JLabel caTierLabel = new JLabel("-");
	private final JLabel caTasksLabel = new JLabel("CA: --");
	private final JLabel clogSummaryLabel = new JLabel("CLog: --");
	private final JPanel clanRow = new JPanel(new BorderLayout(4, 0));
	private final JLabel clanAvatarLabel = new JLabel();
	private final JLabel clanNameLabel = new JLabel("");
	private final JLabel clanTitleLabel = new JLabel("");
	private String currentClanLinkUrl;
	private final JLabel profitTitleLabel = new JLabel("Real Profit");
	private final JLabel realProfitValue = new JLabel("--");
	private final JLabel expectedProfitValue = new JLabel("--");
	private final JLabel ehbValue = new JLabel("-");
	private final JLabel ehpValue = new JLabel("--");
	private JPanel ehbCell;
	private JPanel ehpCell;
	private final JLabel ttmValue = new JLabel("--");
	private final JLabel totalBossKcValue = new JLabel("-");
	private final JLabel questsValue = new JLabel("--");
	private final JLabel diariesValue = new JLabel("--");
	private final JPanel latestBox = new JPanel();
	private final JPanel latestDropRow = new JPanel(new BorderLayout(4, 0));
	private final JLabel latestDropIcon = new JLabel();
	private final JLabel latestDropText = new JLabel("");
	private final JLabel latestDropVal = new JLabel("");
	private final JPanel latestCaRow = new JPanel(new BorderLayout(4, 0));
	private final JLabel latestCaIcon = new JLabel();
	private final JLabel latestCaText = new JLabel("");

	// Collapsible Achievement Diaries breakdown
	private final JButton diariesToggleBtn = new JButton("▸ Achievement Diaries");
	private final JPanel diariesContainer = new JPanel();
	private boolean diariesExpanded = false;

	// Collapsible Combat Achievements breakdown
	private final JButton caToggleBtn = new JButton("▸ Combat Achievements");
	private final JPanel caContainer = new JPanel();
	private boolean caExpanded = false;

	// Collapsible Verified Rare Drops
	private final JButton dropsToggleBtn = new JButton("▸ Verified Rare Drops");
	private final JPanel dropsContainer = new JPanel();
	private boolean dropsExpanded = false;

	// Collapsible Pets grid (real OSRS pet icons)
	private final JButton petsToggleBtn = new JButton("▸ Pets");
	private final JPanel petsContainer = new JPanel();
	private boolean petsExpanded = false;

	// Collapsible Account Progress bars (replaces Radar Chart)
	private final JButton progressToggleBtn = new JButton("▾ Account Progress");
	private final AccountProgressPanel progressPanel = new AccountProgressPanel();
	private boolean progressExpanded;

	// Collapsible Skills
	private final JButton skillsToggleBtn = new JButton("▾ Skills");
	private final JPanel skillsWrapper = new JPanel();
	private final JPanel skillsGrid = new JPanel();
	private final JPanel overallBar = new JPanel();
	private final JLabel overallLabel = new JLabel("--");
	private final JLabel overallXpLabel = new JLabel("");
	private boolean skillsExpanded = true;

	// Bosses controls
	private final JCheckBox hideUnrankedCheck = new JCheckBox("Hide --");
	private final JCheckBox groupCheck = new JCheckBox("Group");
	private final JCheckBox compareMeCheck = new JCheckBox("Compare");
	private final JComboBox<String> viewModeBox = new JComboBox<>(new String[]{ "KC + GP", "GP Only", "KC Only" });
	private final JComboBox<String> sortModeBox = new JComboBox<>(new String[]{ "Sort: Profit", "Sort: KC", "Sort: A-Z" });
	private final JTextField bossFilterField = new JTextField();

	private final JPanel bossesContainer = new JPanel();
	private final Set<BossCategory> collapsedCategories = new HashSet<>();

	private String currentPlayer;
	private HiscoreEndpoint currentEndpoint = HiscoreEndpoint.NORMAL;
	private HiscoreResult currentResult;
	private HiscoreResult selfResult;
	private AccountAnalytics currentAnalytics;
	private RuneProfileData currentRuneProfile;
	private WiseOldManClient.WomStats currentWomStats;

	public SmartHiscoresPanel(
		SmartHiscoresConfig config,
		LiveSessionTracker liveTracker,
		NameAutocompleter autocompleter,
		SpriteManager spriteManager,
		ItemManager itemManager,
		BiConsumer<String, HiscoreEndpoint> lookupAction,
		Supplier<String> localPlayerNameSupplier)
	{
		super(false);
		this.config = config;
		this.liveTracker = liveTracker;
		this.autocompleter = autocompleter;
		this.spriteManager = spriteManager;
		this.itemManager = itemManager;
		this.lookupAction = lookupAction;
		this.localPlayerNameSupplier = localPlayerNameSupplier;
		this.progressExpanded = config.showRadarChart();

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		ScrollablePanel content = contentPanel;
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);
		content.setBorder(new EmptyBorder(6, 6, 8, 6));

		content.add(buildSearchSection());
		content.add(Box.createVerticalStrut(4));

		statusLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		statusLabel.setFont(FontManager.getRunescapeSmallFont());
		statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(statusLabel);
		content.add(Box.createVerticalStrut(5));

		// 1st at the very top: Native 3-column Skills section
		styleSectionButton(skillsToggleBtn);
		skillsToggleBtn.setVisible(false);
		skillsToggleBtn.addActionListener(e -> {
			skillsExpanded = !skillsExpanded;
			skillsToggleBtn.setText(skillsExpanded ? "▾ Skills" : "▸ Skills");
			skillsWrapper.setVisible(skillsExpanded);
			revalidate();
		});
		content.add(skillsToggleBtn);

		buildSkillsSection();
		skillsWrapper.setVisible(false);
		content.add(skillsWrapper);
		content.add(Box.createVerticalStrut(5));

		// 2nd (below Skills): Account Summary Card (Flag, CA, Clan, Profit, EHB/EHP/TTM, Quests/Diaries, Latest)
		buildSummaryCard();
		summaryCard.setVisible(false);
		content.add(summaryCard);
		content.add(Box.createVerticalStrut(5));

		// Combat Achievements collapsible breakdown
		styleSectionButton(caToggleBtn);
		caToggleBtn.setVisible(false);
		caToggleBtn.addActionListener(e -> {
			caExpanded = !caExpanded;
			updateSectionTitles();
			caContainer.setVisible(caExpanded);
			revalidate();
		});
		content.add(caToggleBtn);

		caContainer.setLayout(new BoxLayout(caContainer, BoxLayout.Y_AXIS));
		caContainer.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		caContainer.setBorder(new EmptyBorder(4, 5, 4, 5));
		caContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
		caContainer.setVisible(false);
		content.add(caContainer);
		content.add(Box.createVerticalStrut(4));

		// Achievement Diaries collapsible breakdown
		styleSectionButton(diariesToggleBtn);
		diariesToggleBtn.setVisible(false);
		diariesToggleBtn.addActionListener(e -> {
			diariesExpanded = !diariesExpanded;
			updateSectionTitles();
			diariesContainer.setVisible(diariesExpanded);
			revalidate();
		});
		content.add(diariesToggleBtn);

		diariesContainer.setLayout(new BoxLayout(diariesContainer, BoxLayout.Y_AXIS));
		diariesContainer.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		diariesContainer.setBorder(new EmptyBorder(4, 5, 4, 5));
		diariesContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
		diariesContainer.setVisible(false);
		content.add(diariesContainer);
		content.add(Box.createVerticalStrut(4));

		// Verified Rare Drops collapsible section
		styleSectionButton(dropsToggleBtn);
		dropsToggleBtn.setVisible(false);
		dropsToggleBtn.addActionListener(e -> {
			dropsExpanded = !dropsExpanded;
			updateSectionTitles();
			dropsContainer.setVisible(dropsExpanded);
			revalidate();
		});
		content.add(dropsToggleBtn);

		dropsContainer.setLayout(new BoxLayout(dropsContainer, BoxLayout.Y_AXIS));
		dropsContainer.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		dropsContainer.setBorder(new EmptyBorder(4, 5, 4, 5));
		dropsContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
		dropsContainer.setVisible(false);
		content.add(dropsContainer);
		content.add(Box.createVerticalStrut(4));

		// Pets collapsible grid (real OSRS pet icons)
		styleSectionButton(petsToggleBtn);
		petsToggleBtn.setVisible(false);
		petsToggleBtn.addActionListener(e -> {
			petsExpanded = !petsExpanded;
			updateSectionTitles();
			petsContainer.setVisible(petsExpanded);
			revalidate();
		});
		content.add(petsToggleBtn);

		petsContainer.setLayout(new GridLayout(0, 5, 3, 3));
		petsContainer.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		petsContainer.setBorder(new EmptyBorder(4, 4, 4, 4));
		petsContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
		petsContainer.setVisible(false);
		content.add(petsContainer);
		content.add(Box.createVerticalStrut(4));

		// Account Progress bars (replaces Radar Chart)
		styleSectionButton(progressToggleBtn);
		progressToggleBtn.setText(progressExpanded ? "▾ Account Progress" : "▸ Account Progress");
		progressToggleBtn.setVisible(false);
		progressToggleBtn.addActionListener(e -> {
			progressExpanded = !progressExpanded;
			progressToggleBtn.setText(progressExpanded ? "▾ Account Progress" : "▸ Account Progress");
			progressPanel.setVisible(progressExpanded);
			revalidate();
		});
		content.add(progressToggleBtn);
		progressPanel.setVisible(false);
		content.add(progressPanel);
		content.add(Box.createVerticalStrut(6));

		// Boss controls + Bosses 2-col icon grid
		content.add(buildControlsSection());
		content.add(Box.createVerticalStrut(5));

		bossesContainer.setLayout(new BoxLayout(bossesContainer, BoxLayout.Y_AXIS));
		bossesContainer.setBackground(ColorScheme.DARK_GRAY_COLOR);
		bossesContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(bossesContainer);

		JScrollPane scrollPane = new JScrollPane(content);
		scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scrollPane.setBorder(null);
		scrollPane.getVerticalScrollBar().setUnitIncrement(16);
		add(scrollPane, BorderLayout.CENTER);
	}

	private JPanel buildSearchSection()
	{
		JPanel wrapper = new JPanel();
		wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
		wrapper.setBackground(ColorScheme.DARK_GRAY_COLOR);
		wrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

		searchBar.setIcon(IconTextField.Icon.SEARCH);
		searchBar.setPreferredSize(new Dimension(100, 30));
		searchBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		searchBar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		searchBar.setHoverBackgroundColor(ColorScheme.DARK_GRAY_HOVER_COLOR);
		searchBar.addKeyListener(autocompleter);
		searchBar.addActionListener(e -> triggerLookup(searchBar.getText()));
		searchBar.addClearListener(() -> searchBar.setText(""));
		wrapper.add(searchBar);
		wrapper.add(Box.createVerticalStrut(4));

		JPanel row = new JPanel(new BorderLayout(4, 0));
		row.setBackground(ColorScheme.DARK_GRAY_COLOR);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));

		endpointBox.addItem(new EndpointItem("Normal", HiscoreEndpoint.NORMAL));
		endpointBox.addItem(new EndpointItem("Ironman", HiscoreEndpoint.IRONMAN));
		endpointBox.addItem(new EndpointItem("HCIM", HiscoreEndpoint.HARDCORE_IRONMAN));
		endpointBox.addItem(new EndpointItem("UIM", HiscoreEndpoint.ULTIMATE_IRONMAN));
		endpointBox.addItem(new EndpointItem("Deadman", HiscoreEndpoint.DEADMAN));
		endpointBox.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		endpointBox.setForeground(Color.WHITE);
		endpointBox.setFont(FontManager.getRunescapeSmallFont());
		row.add(endpointBox, BorderLayout.CENTER);

		JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
		btns.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JButton meBtn = createSmallButton("Me");
		meBtn.setToolTipText("Load your own account (live tracking)");
		meBtn.addActionListener(e -> {
			String localName = localPlayerNameSupplier.get();
			if (localName != null && !localName.isEmpty())
			{
				searchBar.setText(localName);
				triggerLookup(localName);
			}
			else
			{
				setStatus("Log in to load your account.");
			}
		});

		JButton refreshBtn = createSmallButton("↻");
		refreshBtn.setToolTipText("Refresh Hiscores & RuneProfile");
		refreshBtn.addActionListener(e -> refreshCurrentLookup());

		btns.add(meBtn);
		btns.add(refreshBtn);
		row.add(btns, BorderLayout.EAST);

		wrapper.add(row);
		return wrapper;
	}

	private void buildSummaryCard()
	{
		summaryCard.setLayout(new BoxLayout(summaryCard, BoxLayout.Y_AXIS));
		summaryCard.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		summaryCard.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(6, 7, 7, 7)
		));
		summaryCard.setAlignmentX(Component.LEFT_ALIGNMENT);

		// Row 1: Player Name + LIVE badge | Combat Achievement Tier Icon + Name
		JPanel topRow = new JPanel(new BorderLayout(4, 0));
		topRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);

		JPanel nameLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		nameLeft.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		countryFlagLabel.setVisible(false);
		playerNameLabel.setForeground(Color.WHITE);
		playerNameLabel.setFont(FontManager.getRunescapeBoldFont());
		combatLevelLabel.setForeground(PROFIT_GOLD);
		combatLevelLabel.setFont(FontManager.getRunescapeSmallFont());
		nameLeft.add(countryFlagLabel);
		nameLeft.add(playerNameLabel);
		nameLeft.add(combatLevelLabel);

		JPanel caRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
		caRight.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		caIconLabel.setPreferredSize(new Dimension(18, 18));
		caTierLabel.setFont(FontManager.getRunescapeSmallFont());
		caRight.add(caIconLabel);
		caRight.add(caTierLabel);

		topRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		topRow.add(nameLeft, BorderLayout.WEST);
		topRow.add(caRight, BorderLayout.EAST);
		summaryCard.add(topRow);
		summaryCard.add(Box.createVerticalStrut(3));

		// Row 2: CA Tasks (X/655) & CLog (X/Y)
		JPanel progressRow = new JPanel(new BorderLayout(4, 0));
		progressRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		progressRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		caTasksLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		caTasksLabel.setFont(FontManager.getRunescapeSmallFont());
		clogSummaryLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		clogSummaryLabel.setFont(FontManager.getRunescapeSmallFont());
		progressRow.add(caTasksLabel, BorderLayout.WEST);
		progressRow.add(clogSummaryLabel, BorderLayout.EAST);
		summaryCard.add(progressRow);
		summaryCard.add(Box.createVerticalStrut(4));

		// Clan row (Avatar + Clan Name + Role)
		clanRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		clanRow.setBorder(new EmptyBorder(3, 5, 3, 5));
		clanRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		clanRow.setVisible(false);

		JPanel clanLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		clanLeft.setOpaque(false);
		clanAvatarLabel.setPreferredSize(new Dimension(18, 18));
		clanNameLabel.setForeground(Color.WHITE);
		clanNameLabel.setFont(FontManager.getRunescapeSmallFont());
		clanLeft.add(clanAvatarLabel);
		clanLeft.add(clanNameLabel);

		clanTitleLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		clanTitleLabel.setFont(FontManager.getRunescapeSmallFont());
		clanRow.add(clanLeft, BorderLayout.WEST);
		clanRow.add(clanTitleLabel, BorderLayout.EAST);
		clanRow.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseEntered(MouseEvent e)
			{
				if (currentClanLinkUrl != null)
				{
					clanRow.setBackground(ColorScheme.DARK_GRAY_HOVER_COLOR);
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				clanRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
			}

			@Override
			public void mouseClicked(MouseEvent e)
			{
				if (currentClanLinkUrl != null)
				{
					LinkBrowser.browse(currentClanLinkUrl);
				}
			}
		});
		summaryCard.add(clanRow);
		summaryCard.add(Box.createVerticalStrut(4));

		// Row 3: 4x2 Metrics Grid (Real Profit, Expected, EHB, EHP, Time to Max, Boss KC, Quests, Diaries)
		JPanel metricsGrid = new JPanel(new GridLayout(4, 2, 4, 4));
		metricsGrid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		metricsGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
		metricsGrid.add(buildMetricCell(profitTitleLabel, realProfitValue, VERIFIED_GREEN));
		metricsGrid.add(buildMetricCell(new JLabel("Expected"), expectedProfitValue, PROFIT_GOLD));
		ehbCell = buildMetricCell(new JLabel("EHB"), ehbValue, Color.WHITE);
		ehpCell = buildMetricCell(new JLabel("EHP"), ehpValue, Color.WHITE);
		metricsGrid.add(ehbCell);
		metricsGrid.add(ehpCell);
		metricsGrid.add(buildMetricCell(new JLabel("Time to Max"), ttmValue, Color.WHITE));
		metricsGrid.add(buildMetricCell(new JLabel("Boss KC"), totalBossKcValue, Color.WHITE));
		metricsGrid.add(buildMetricCell(new JLabel("Quests"), questsValue, Color.WHITE));
		metricsGrid.add(buildMetricCell(new JLabel("Diaries"), diariesValue, Color.WHITE));
		summaryCard.add(metricsGrid);
		summaryCard.add(Box.createVerticalStrut(4));

		// Row 4: Latest Drop & Latest CA
		latestBox.setLayout(new BoxLayout(latestBox, BoxLayout.Y_AXIS));
		latestBox.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		latestBox.setAlignmentX(Component.LEFT_ALIGNMENT);
		latestBox.setVisible(false);

		latestDropRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		latestDropRow.setBorder(new EmptyBorder(3, 5, 3, 5));
		latestDropRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		latestDropIcon.setPreferredSize(new Dimension(18, 18));
		latestDropText.setForeground(Color.WHITE);
		latestDropText.setFont(FontManager.getRunescapeSmallFont());
		latestDropVal.setForeground(VERIFIED_GREEN);
		latestDropVal.setFont(FontManager.getRunescapeSmallFont());
		latestDropRow.add(latestDropIcon, BorderLayout.WEST);
		latestDropRow.add(latestDropText, BorderLayout.CENTER);
		latestDropRow.add(latestDropVal, BorderLayout.EAST);
		latestBox.add(latestDropRow);
		latestBox.add(Box.createVerticalStrut(3));

		latestCaRow.setBackground(ColorScheme.DARK_GRAY_COLOR);
		latestCaRow.setBorder(new EmptyBorder(3, 5, 3, 5));
		latestCaRow.setAlignmentX(Component.LEFT_ALIGNMENT);
		latestCaIcon.setPreferredSize(new Dimension(18, 18));
		latestCaText.setForeground(Color.WHITE);
		latestCaText.setFont(FontManager.getRunescapeSmallFont());
		latestCaRow.add(latestCaIcon, BorderLayout.WEST);
		latestCaRow.add(latestCaText, BorderLayout.CENTER);
		latestBox.add(latestCaRow);

		summaryCard.add(latestBox);
	}

	private JPanel buildMetricCell(JLabel titleLbl, JLabel valueLabel, Color valueColor)
	{
		JPanel cell = new JPanel(new BorderLayout(0, 1));
		cell.setBackground(ColorScheme.DARK_GRAY_COLOR);
		cell.setBorder(new EmptyBorder(4, 6, 4, 6));

		titleLbl.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		titleLbl.setFont(FontManager.getRunescapeSmallFont());

		valueLabel.setForeground(valueColor);
		valueLabel.setFont(FontManager.getRunescapeBoldFont());

		cell.add(titleLbl, BorderLayout.NORTH);
		cell.add(valueLabel, BorderLayout.SOUTH);
		return cell;
	}

	private void buildSkillsSection()
	{
		skillsWrapper.setLayout(new BoxLayout(skillsWrapper, BoxLayout.Y_AXIS));
		skillsWrapper.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		skillsWrapper.setBorder(new EmptyBorder(4, 4, 4, 4));
		skillsWrapper.setAlignmentX(Component.LEFT_ALIGNMENT);

		skillsGrid.setLayout(new GridLayout(0, 3, 2, 2));
		skillsGrid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		skillsWrapper.add(skillsGrid);
		skillsWrapper.add(Box.createVerticalStrut(4));

		overallBar.setLayout(new BorderLayout(4, 0));
		overallBar.setBackground(ColorScheme.DARK_GRAY_COLOR);
		overallBar.setBorder(new EmptyBorder(4, 6, 4, 6));
		overallLabel.setForeground(Color.WHITE);
		overallLabel.setFont(FontManager.getRunescapeBoldFont());
		overallXpLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		overallXpLabel.setFont(FontManager.getRunescapeSmallFont());
		overallBar.add(overallLabel, BorderLayout.WEST);
		overallBar.add(overallXpLabel, BorderLayout.EAST);
		skillsWrapper.add(overallBar);
	}

	private JPanel buildControlsSection()
	{
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		panel.setBorder(new EmptyBorder(5, 5, 5, 5));
		panel.setAlignmentX(Component.LEFT_ALIGNMENT);

		hideUnrankedCheck.setSelected(false);
		groupCheck.setSelected(!config.sortByKcByDefault());
		compareMeCheck.setSelected(false);

		styleCheckBox(hideUnrankedCheck);
		styleCheckBox(groupCheck);
		styleCheckBox(compareMeCheck);

		hideUnrankedCheck.addActionListener(e -> renderCurrentData());
		groupCheck.addActionListener(e -> renderCurrentData());
		compareMeCheck.addActionListener(e -> renderCurrentData());

		JPanel checkRow = new JPanel(new GridLayout(1, 3, 2, 0));
		checkRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		checkRow.add(hideUnrankedCheck);
		checkRow.add(groupCheck);
		checkRow.add(compareMeCheck);
		panel.add(checkRow);
		panel.add(Box.createVerticalStrut(4));

		styleCombo(viewModeBox);
		styleCombo(sortModeBox);
		viewModeBox.addActionListener(e -> renderCurrentData());
		sortModeBox.addActionListener(e -> renderCurrentData());

		JPanel dropRow = new JPanel(new GridLayout(1, 2, 4, 0));
		dropRow.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		dropRow.add(viewModeBox);
		dropRow.add(sortModeBox);
		panel.add(dropRow);
		panel.add(Box.createVerticalStrut(4));

		bossFilterField.setBackground(ColorScheme.DARK_GRAY_COLOR);
		bossFilterField.setForeground(Color.WHITE);
		bossFilterField.setCaretColor(Color.WHITE);
		bossFilterField.setFont(FontManager.getRunescapeSmallFont());
		bossFilterField.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(3, 6, 3, 6)
		));
		bossFilterField.setToolTipText("Filter bosses by name...");
		bossFilterField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e) { renderCurrentData(); }
			@Override
			public void removeUpdate(DocumentEvent e) { renderCurrentData(); }
			@Override
			public void changedUpdate(DocumentEvent e) { renderCurrentData(); }
		});
		panel.add(bossFilterField);

		return panel;
	}

	private void styleSectionButton(JButton btn)
	{
		btn.setAlignmentX(Component.LEFT_ALIGNMENT);
		btn.setHorizontalAlignment(SwingConstants.LEFT);
		btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
		btn.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		btn.setForeground(Color.WHITE);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setFocusPainted(false);
		btn.setBorder(new EmptyBorder(4, 6, 4, 6));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	private void styleCheckBox(JCheckBox cb)
	{
		cb.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		cb.setForeground(Color.LIGHT_GRAY);
		cb.setFocusPainted(false);
		cb.setFont(FontManager.getRunescapeSmallFont());
	}

	private void styleCombo(JComboBox<String> cb)
	{
		cb.setBackground(ColorScheme.DARK_GRAY_COLOR);
		cb.setForeground(Color.WHITE);
		cb.setFont(FontManager.getRunescapeSmallFont());
	}

	private JButton createSmallButton(String text)
	{
		JButton btn = new JButton(text);
		btn.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		btn.setForeground(Color.WHITE);
		btn.setFocusPainted(false);
		btn.setFont(FontManager.getRunescapeSmallFont());
		btn.setBorder(new EmptyBorder(3, 7, 3, 7));
		btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return btn;
	}

	public void refreshCurrentLookup()
	{
		String name = (currentPlayer != null && !currentPlayer.isEmpty()) ? currentPlayer : searchBar.getText();
		triggerLookup(name);
	}

	public void triggerLookup(String username)
	{
		if (username == null || username.trim().isEmpty())
		{
			return;
		}
		String trimmed = username.trim();
		autocompleter.addRecentSearch(trimmed);
		searchBar.setText(trimmed);
		EndpointItem item = (EndpointItem) endpointBox.getSelectedItem();
		HiscoreEndpoint endpoint = (item != null) ? item.endpoint : HiscoreEndpoint.NORMAL;
		setStatus("Loading " + trimmed + "...");
		lookupAction.accept(trimmed, endpoint);
	}

	public void setStatus(String message)
	{
		SwingUtilities.invokeLater(() -> statusLabel.setText(message));
	}

	public void setSelfResult(HiscoreResult result)
	{
		this.selfResult = result;
	}

	public void setDetectedEndpoint(HiscoreEndpoint detected)
	{
		if (detected == null)
		{
			return;
		}
		SwingUtilities.invokeLater(() -> {
			for (int i = 0; i < endpointBox.getItemCount(); i++)
			{
				EndpointItem item = endpointBox.getItemAt(i);
				if (item != null && item.endpoint == detected)
				{
					endpointBox.setSelectedIndex(i);
					break;
				}
			}
		});
	}

	public void displayResult(String username, HiscoreResult result, HiscoreEndpoint endpoint)
	{
		SwingUtilities.invokeLater(() -> {
			boolean samePlayer = currentPlayer != null && currentPlayer.equalsIgnoreCase(username);
			this.currentPlayer = username;
			this.currentEndpoint = (endpoint != null) ? endpoint : HiscoreEndpoint.NORMAL;
			this.currentResult = result;
			if (!samePlayer)
			{
				this.currentRuneProfile = null;
				this.currentWomStats = null;
			}
			renderCurrentData();
		});
	}

	public void displayRuneProfile(String username, RuneProfileData rpData)
	{
		SwingUtilities.invokeLater(() -> {
			if (currentPlayer != null && currentPlayer.equalsIgnoreCase(username))
			{
				this.currentRuneProfile = rpData;
				renderCurrentData();
			}
		});
	}

	public void displayWiseOldMan(String username, WiseOldManClient.WomStats wom)
	{
		SwingUtilities.invokeLater(() -> {
			if (currentPlayer != null && currentPlayer.equalsIgnoreCase(username))
			{
				this.currentWomStats = wom;
				renderCurrentData();
			}
		});
	}

	public void refreshLiveIfViewingSelf()
	{
		SwingUtilities.invokeLater(() -> {
			if (isViewingSelf() && currentResult != null)
			{
				renderCurrentData();
			}
		});
	}

	private String resolveDisplayName()
	{
		if (currentRuneProfile != null && currentRuneProfile.isFound()
			&& currentRuneProfile.getUsername() != null && !currentRuneProfile.getUsername().isEmpty())
		{
			return currentRuneProfile.getUsername();
		}
		if (currentWomStats != null && currentWomStats.isFound()
			&& currentWomStats.getDisplayName() != null && !currentWomStats.getDisplayName().isEmpty())
		{
			return currentWomStats.getDisplayName();
		}
		if (isViewingSelf())
		{
			String local = localPlayerNameSupplier.get();
			if (local != null && !local.isEmpty())
			{
				return local;
			}
		}
		if (autocompleter != null && currentPlayer != null)
		{
			String exact = autocompleter.findExactCaseName(currentPlayer);
			if (exact != null && !exact.isEmpty())
			{
				return exact;
			}
		}
		return currentPlayer != null ? currentPlayer : "-";
	}

	private boolean isViewingSelf()
	{
		String localName = localPlayerNameSupplier.get();
		return localName != null && currentPlayer != null
			&& localName.equalsIgnoreCase(currentPlayer);
	}

	private void updateSectionTitles()
	{
		if (currentRuneProfile != null && currentRuneProfile.isCaFound())
		{
			caToggleBtn.setText((caExpanded ? "▾ " : "▸ ") + "Combat Achievements ("
				+ currentRuneProfile.getCaCompleted() + "/" + currentRuneProfile.getCaTotal() + ")");
		}
		else
		{
			caToggleBtn.setText((caExpanded ? "▾ " : "▸ ") + "Combat Achievements");
		}

		int dropCount = (currentRuneProfile != null && currentRuneProfile.getTopDrops() != null)
			? currentRuneProfile.getTopDrops().size() : 0;
		dropsToggleBtn.setText((dropsExpanded ? "▾ " : "▸ ") + "Verified Rare Drops (" + dropCount + ")");

		if (currentRuneProfile != null && currentRuneProfile.getPetsTotal() > 0)
		{
			petsToggleBtn.setText((petsExpanded ? "▾ " : "▸ ") + "Pets ("
				+ currentRuneProfile.getPetsObtained() + "/" + currentRuneProfile.getPetsTotal() + ")");
		}
		else
		{
			petsToggleBtn.setText((petsExpanded ? "▾ " : "▸ ") + "Pets");
		}

		if (currentRuneProfile != null && currentRuneProfile.getDiariesTotal() > 0)
		{
			diariesToggleBtn.setText((diariesExpanded ? "▾ " : "▸ ") + "Achievement Diaries ("
				+ currentRuneProfile.getDiariesCompleted() + "/" + currentRuneProfile.getDiariesTotal() + ")");
		}
		else
		{
			diariesToggleBtn.setText((diariesExpanded ? "▾ " : "▸ ") + "Achievement Diaries");
		}
	}

	private void renderCurrentData()
	{
		if (currentResult == null)
		{
			return;
		}

		boolean viewingSelf = isViewingSelf();
		Map<String, Long> liveKc = viewingSelf ? liveTracker.getLiveBossKc() : null;
		Map<String, Long> liveDeltas = viewingSelf ? liveTracker.getSessionBossDeltas() : null;

		currentAnalytics = AccountAnalytics.compute(currentResult, liveKc, liveDeltas);
		boolean hasRp = currentRuneProfile != null && currentRuneProfile.isFound();

		playerNameLabel.setText(resolveDisplayName());
		combatLevelLabel.setText("(Cmb " + currentAnalytics.getCombatLevel() + ")");

		// Native Jagex Hiscores Collection Log count (works even without RuneProfile!)
		Skill clogSkill = currentResult.getSkill(HiscoreSkill.COLLECTIONS_LOGGED);
		int nativeClog = (clogSkill != null && clogSkill.getLevel() > 0) ? clogSkill.getLevel() : 0;

		// Combat Achievement Tier + Icon + X/655
		if (hasRp && currentRuneProfile.isCaFound())
		{
			caTierLabel.setText(currentRuneProfile.getCaTierName());
			caTierLabel.setForeground(currentRuneProfile.getCaTierColor());
			caTierLabel.setVisible(true);
			if (currentRuneProfile.getCaTierItemId() > 0)
			{
				applyItemIcon(caIconLabel, currentRuneProfile.getCaTierItemId(), 18);
				caIconLabel.setVisible(true);
			}
			else
			{
				caIconLabel.setVisible(false);
			}
			caTasksLabel.setText("CA: " + currentRuneProfile.getCaCompleted() + "/" + currentRuneProfile.getCaTotal());
			caTasksLabel.setForeground(currentRuneProfile.getCaTierColor());
			clogSummaryLabel.setText("CLog: " + QuantityFormatter.formatNumber(currentRuneProfile.getClogObtained())
				+ "/" + QuantityFormatter.formatNumber(currentRuneProfile.getClogTotal()));
			clogSummaryLabel.setForeground(PROFIT_GOLD);
		}
		else
		{
			caIconLabel.setVisible(false);
			caTierLabel.setVisible(false);
			caTasksLabel.setText(config.enableRuneProfileApi() ? "CA: N/A" : "CA: Enable RP");
			caTasksLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			if (nativeClog > 0)
			{
				clogSummaryLabel.setText("CLog: " + QuantityFormatter.formatNumber(nativeClog));
				clogSummaryLabel.setForeground(PROFIT_GOLD);
			}
			else
			{
				clogSummaryLabel.setText("CLog: --");
				clogSummaryLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			}
		}

		// Real Profit (RuneProfile) AND Expected Profit (from KC) side by side
		long expectedTotalGp = currentAnalytics.getEstimatedBossGp();
		expectedProfitValue.setText(QuantityFormatter.quantityToStackSize(expectedTotalGp) + " GP");

		if (hasRp && currentRuneProfile.getTotalVerifiedBossGp() > 0)
		{
			long realTotalGp = currentRuneProfile.getTotalVerifiedBossGp();
			profitTitleLabel.setText("Real Profit");
			realProfitValue.setText(QuantityFormatter.quantityToStackSize(realTotalGp) + " GP");
			realProfitValue.setForeground(VERIFIED_GREEN);
			long luckDiff = realTotalGp - expectedTotalGp;
			String luckSign = luckDiff >= 0 ? "+" : "-";
			realProfitValue.setToolTipText("Verified RuneProfile drops vs Expected: "
				+ luckSign + QuantityFormatter.quantityToStackSize(Math.abs(luckDiff)) + " GP");
		}
		else
		{
			profitTitleLabel.setText("Real Profit");
			realProfitValue.setText(config.enableRuneProfileApi() ? "No RP" : "RP Off");
			realProfitValue.setForeground(Color.GRAY);
			realProfitValue.setToolTipText("Enable RuneProfile API in plugin settings for verified drops");
		}

		boolean isMaxed = isAccountMaxed(viewingSelf);
		boolean hasWom = currentWomStats != null && currentWomStats.isFound();

		// Country flag from Wise Old Man before username
		if (hasWom && currentWomStats.getCountry() != null && !currentWomStats.getCountry().isEmpty())
		{
			ImageIcon flag = CountryFlagUtil.getFlagIcon(currentWomStats.getCountry());
			countryFlagLabel.setIcon(flag);
			countryFlagLabel.setToolTipText("Country (WOM): " + CountryFlagUtil.getCountryDisplayName(currentWomStats.getCountry()));
			countryFlagLabel.setVisible(flag != null);
		}
		else
		{
			countryFlagLabel.setIcon(null);
			countryFlagLabel.setVisible(false);
		}
		if (hasWom)
		{
			ehbValue.setText(QuantityFormatter.formatNumber(Math.round(currentWomStats.getEhb())));
			ehbValue.setForeground(VERIFIED_GREEN);
			String ehbTip = String.format(Locale.US,
				"<html><b>EHB (Efficient Hours Bossed)</b><br>Hours spent bossing at efficient kill rates.<br>Exact: <b>%.2f</b></html>",
				currentWomStats.getEhb());
			ehbValue.setToolTipText(ehbTip);
			ehbCell.setToolTipText(ehbTip);

			ehpValue.setText(QuantityFormatter.formatNumber(Math.round(currentWomStats.getEhp())));
			ehpValue.setForeground(Color.WHITE);
			String ehpTip = String.format(Locale.US,
				"<html><b>EHP (Efficient Hours Played)</b><br>Hours spent skilling at efficient XP rates.<br>Exact: <b>%.2f</b></html>",
				currentWomStats.getEhp());
			ehpValue.setToolTipText(ehpTip);
			ehpCell.setToolTipText(ehpTip);

			if (isMaxed || currentWomStats.getTtm() <= 0.01)
			{
				ttmValue.setText("Maxed");
				ttmValue.setForeground(PROFIT_GOLD);
			}
			else
			{
				ttmValue.setText(String.format(Locale.US, "%.1fh", currentWomStats.getTtm()));
				ttmValue.setForeground(Color.WHITE);
			}
			ttmValue.setToolTipText(String.format(Locale.US,
				"Time to Max: %.1fh (Time to 200m all: %.0fh)",
				currentWomStats.getTtm(), currentWomStats.getTt200m()));
		}
		else
		{
			String womState = !config.enableWiseOldManApi()
				? "Off"
				: (currentWomStats == null ? "..." : "--");

			ehbValue.setText(womState);
			ehbValue.setForeground(Color.GRAY);
			String ehbTip = "<html><b>EHB (Efficient Hours Bossed)</b><br>Hours spent bossing at efficient kill rates.</html>";
			ehbValue.setToolTipText(ehbTip);
			ehbCell.setToolTipText(ehbTip);

			ehpValue.setText(womState);
			ehpValue.setForeground(Color.GRAY);
			String ehpTip = "<html><b>EHP (Efficient Hours Played)</b><br>Hours spent skilling at efficient XP rates.</html>";
			ehpValue.setToolTipText(ehpTip);
			ehpCell.setToolTipText(ehpTip);

			if (isMaxed)
			{
				ttmValue.setText("Maxed");
				ttmValue.setForeground(PROFIT_GOLD);
				ttmValue.setToolTipText("All 24 skills level 99!");
			}
			else
			{
				ttmValue.setText(womState);
				ttmValue.setForeground(Color.GRAY);
				ttmValue.setToolTipText("Estimated hours remaining to reach level 99 in all skills.");
			}
		}

		totalBossKcValue.setText(QuantityFormatter.formatNumber(currentAnalytics.getTotalBossKc()));

		// Quests Completed & Achievement Diaries Completed
		if (hasRp && currentRuneProfile.getQuestsTotal() > 0)
		{
			questsValue.setText(currentRuneProfile.getQuestsCompleted() + "/" + currentRuneProfile.getQuestsTotal());
			questsValue.setForeground(currentRuneProfile.getQuestsCompleted() >= currentRuneProfile.getQuestsTotal()
				? VERIFIED_GREEN : Color.WHITE);
			questsValue.setToolTipText("Quests Completed: " + currentRuneProfile.getQuestsCompleted()
				+ "/" + currentRuneProfile.getQuestsTotal()
				+ " (" + currentRuneProfile.getQuestPointsEarned() + "/" + currentRuneProfile.getQuestPointsTotal() + " QP)");
		}
		else
		{
			questsValue.setText("--");
			questsValue.setForeground(Color.GRAY);
			questsValue.setToolTipText("Enable RuneProfile API in settings for Quests");
		}

		if (hasRp && currentRuneProfile.getDiariesTotal() > 0)
		{
			diariesValue.setText(currentRuneProfile.getDiariesCompleted() + "/" + currentRuneProfile.getDiariesTotal());
			diariesValue.setForeground(currentRuneProfile.getDiariesCompleted() >= currentRuneProfile.getDiariesTotal()
				? VERIFIED_GREEN : Color.WHITE);
			diariesValue.setToolTipText("Achievement Diary tasks completed");
		}
		else
		{
			diariesValue.setText("--");
			diariesValue.setForeground(Color.GRAY);
			diariesValue.setToolTipText("Enable RuneProfile API in settings for Diaries");
		}

		// Clan display (prefer RuneProfile in-game clan, enrich with WOM avatar & member count)
		String clanName = (hasRp && currentRuneProfile.getClanName() != null && !currentRuneProfile.getClanName().isEmpty())
			? currentRuneProfile.getClanName()
			: (hasWom ? currentWomStats.getClanName() : null);
		String clanRole = (hasRp && currentRuneProfile.getClanTitle() != null && !currentRuneProfile.getClanTitle().isEmpty())
			? currentRuneProfile.getClanTitle()
			: (hasWom ? currentWomStats.getClanRole() : null);

		if (clanName != null && !clanName.isEmpty())
		{
			currentClanLinkUrl = (hasWom && currentWomStats.getClanLinkUrl() != null
				&& !currentWomStats.getClanLinkUrl().isEmpty())
				? currentWomStats.getClanLinkUrl() : null;
			String clanLinkLabel = (hasWom && currentWomStats.getClanLinkLabel() != null)
				? currentWomStats.getClanLinkLabel() : "Website";
			clanNameLabel.setText(clanName);
			clanTitleLabel.setText(clanRole != null ? clanRole : "");
			clanRow.setCursor(currentClanLinkUrl != null
				? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
				: Cursor.getDefaultCursor());
			if (hasWom && currentWomStats.getClanAvatar() != null)
			{
				clanAvatarLabel.setIcon(scaleToIcon(currentWomStats.getClanAvatar(), 18));
				clanAvatarLabel.setVisible(true);
			}
			else
			{
				clanAvatarLabel.setIcon(null);
				clanAvatarLabel.setVisible(false);
			}
			StringBuilder tip = new StringBuilder("<html><b>Clan:</b> ").append(clanName);
			if (clanRole != null && !clanRole.isEmpty())
			{
				tip.append(" (").append(clanRole).append(")");
			}
			if (hasWom && currentWomStats.getClanMembers() > 0)
			{
				tip.append(" • ").append(currentWomStats.getClanMembers()).append(" members");
			}
			if (currentClanLinkUrl != null)
			{
				String linkColor = "Discord".equals(clanLinkLabel) ? "#7289da" : "#5cb8ff";
				tip.append("<br><font color='").append(linkColor).append("'>Click to open Clan ")
					.append(clanLinkLabel).append("</font>");
			}
			tip.append("</html>");
			clanRow.setToolTipText(tip.toString());
			clanRow.setVisible(true);
		}
		else
		{
			currentClanLinkUrl = null;
			clanRow.setCursor(Cursor.getDefaultCursor());
			clanRow.setVisible(false);
		}

		// Latest Drop & Latest CA from RuneProfile /activities
		RuneProfileData.LatestDrop latestDrop = hasRp ? currentRuneProfile.getLatestDrop() : null;
		RuneProfileData.LatestCa latestCa = hasRp ? currentRuneProfile.getLatestCa() : null;

		if (latestDrop != null)
		{
			if (latestDrop.getItemId() > 0)
			{
				applyItemIcon(latestDropIcon, latestDrop.getItemId(), 18);
				latestDropIcon.setVisible(true);
			}
			else
			{
				latestDropIcon.setVisible(false);
			}
			latestDropText.setText(latestDrop.getItemName());
			latestDropVal.setText(latestDrop.getValueGp() > 0
				? QuantityFormatter.quantityToStackSize(latestDrop.getValueGp())
				: "");
			latestDropRow.setToolTipText("<html><b>Latest Drop:</b> " + latestDrop.getItemName()
				+ (latestDrop.getValueGp() > 0 ? "<br>Value: " + QuantityFormatter.formatNumber(latestDrop.getValueGp()) + " GP" : "")
				+ (!latestDrop.getDateText().isEmpty() ? "<br>Date: " + latestDrop.getDateText() : "")
				+ "</html>");
			latestDropRow.setVisible(true);
		}
		else
		{
			latestDropRow.setVisible(false);
		}

		if (latestCa != null)
		{
			if (latestCa.getTierItemId() > 0)
			{
				applyItemIcon(latestCaIcon, latestCa.getTierItemId(), 18);
				latestCaIcon.setVisible(true);
			}
			else
			{
				latestCaIcon.setVisible(false);
			}
			latestCaText.setText(latestCa.getTaskName());
			Color latestCaColor = (currentRuneProfile.isCaFound() && currentRuneProfile.getCaTierColor() != null)
				? currentRuneProfile.getCaTierColor()
				: latestCa.getTierColor();
			latestCaText.setForeground(latestCaColor);
			latestCaRow.setToolTipText("<html><b>Latest CA (" + latestCa.getTierName() + "):</b> "
				+ latestCa.getTaskName()
				+ (!latestCa.getDateText().isEmpty() ? "<br>Date: " + latestCa.getDateText() : "")
				+ "</html>");
			latestCaRow.setVisible(true);
		}
		else
		{
			latestCaRow.setVisible(false);
		}

		latestBox.setVisible(latestDrop != null || latestCa != null);

		summaryCard.setVisible(true);

		// CA Breakdown section
		boolean showCa = hasRp && currentRuneProfile.isCaFound();
		caToggleBtn.setVisible(showCa);
		if (showCa)
		{
			renderCaBreakdown();
			caContainer.setVisible(caExpanded);
		}
		else
		{
			caContainer.setVisible(false);
		}

		// Achievement Diaries collapsible section
		boolean showDiaries = hasRp && currentRuneProfile.getDiaries() != null && !currentRuneProfile.getDiaries().isEmpty();
		diariesToggleBtn.setVisible(showDiaries);
		if (showDiaries)
		{
			renderDiariesBreakdown();
			diariesContainer.setVisible(diariesExpanded);
		}
		else
		{
			diariesContainer.setVisible(false);
		}

		// Verified Rare Drops section
		boolean showDrops = hasRp && !currentRuneProfile.getTopDrops().isEmpty();
		dropsToggleBtn.setVisible(showDrops);
		if (showDrops)
		{
			renderVerifiedDrops();
			dropsContainer.setVisible(dropsExpanded);
		}
		else
		{
			dropsContainer.setVisible(false);
		}

		// Pets collapsible section
		boolean showPets = hasRp && currentRuneProfile.getPets() != null && !currentRuneProfile.getPets().isEmpty();
		petsToggleBtn.setVisible(showPets);
		if (showPets)
		{
			renderPets();
			petsContainer.setVisible(petsExpanded);
		}
		else
		{
			petsContainer.setVisible(false);
		}

		updateSectionTitles();

		progressToggleBtn.setVisible(true);
		progressPanel.updateProgress(currentAnalytics.getTotalLevel(), 2376, nativeClog, currentRuneProfile);
		progressPanel.setVisible(progressExpanded);

		skillsToggleBtn.setVisible(true);
		skillsWrapper.setVisible(skillsExpanded);

		if (!config.enableRuneProfileApi())
		{
			statusLabel.setText("Enable RuneProfile API in settings");
		}
		else if (hasRp)
		{
			statusLabel.setText("Verified via RuneProfile");
		}
		else
		{
			statusLabel.setText("Not on RuneProfile (using est.)");
		}

		renderSkills(viewingSelf);
		renderBosses(viewingSelf);

		contentPanel.revalidate();
		contentPanel.repaint();
		revalidate();
		repaint();
	}

	private void renderPets()
	{
		petsContainer.removeAll();
		List<RuneProfileData.ObtainedDrop> pets = currentRuneProfile.getPets();
		for (RuneProfileData.ObtainedDrop pet : pets)
		{
			JPanel cell = new JPanel(new BorderLayout());
			cell.setBackground(ColorScheme.DARK_GRAY_COLOR);
			cell.setBorder(new EmptyBorder(3, 3, 3, 3));

			JLabel icon = new JLabel("", SwingConstants.CENTER);
			icon.setPreferredSize(new Dimension(28, 28));
			applyItemIcon(icon, pet.getItemId(), 28);
			cell.add(icon, BorderLayout.CENTER);

			if (pet.getQuantity() > 1)
			{
				JLabel qty = new JLabel("x" + pet.getQuantity(), SwingConstants.CENTER);
				qty.setForeground(PROFIT_GOLD);
				qty.setFont(FontManager.getRunescapeSmallFont());
				cell.add(qty, BorderLayout.SOUTH);
			}

			cell.setToolTipText("<html><b>" + pet.getItemName() + "</b>"
				+ (pet.getQuantity() > 1 ? "<br>Obtained: x" + pet.getQuantity() : "")
				+ "</html>");
			petsContainer.add(cell);
		}

		int rem = pets.size() % 5;
		if (rem != 0)
		{
			for (int i = 0; i < 5 - rem; i++)
			{
				JPanel filler = new JPanel();
				filler.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				petsContainer.add(filler);
			}
		}
	}

	private boolean isAccountMaxed(boolean viewingSelf)
	{
		if (currentResult == null)
		{
			return false;
		}
		int countedSkills = 0;
		for (HiscoreSkill hs : HiscoreSkill.values())
		{
			if (hs.getType() != HiscoreSkillType.SKILL)
			{
				continue;
			}
			countedSkills++;
			Skill s = currentResult.getSkill(hs);
			int lvl = (s != null && s.getLevel() > 0) ? s.getLevel() : 0;
			if (viewingSelf)
			{
				Integer liveLvl = liveTracker.getLiveSkillLevel(hs.getName());
				if (liveLvl != null && liveLvl > lvl)
				{
					lvl = liveLvl;
				}
			}
			if (lvl < 99)
			{
				return false;
			}
		}
		return countedSkills > 0;
	}

	private void renderDiariesBreakdown()
	{
		diariesContainer.removeAll();
		for (RuneProfileData.DiaryProgress d : currentRuneProfile.getDiaries())
		{
			JPanel row = new JPanel(new BorderLayout(4, 0));
			row.setBackground(ColorScheme.DARK_GRAY_COLOR);
			row.setBorder(new EmptyBorder(3, 6, 3, 6));
			row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));

			JLabel areaLbl = new JLabel(d.getArea());
			areaLbl.setForeground(Color.WHITE);
			areaLbl.setFont(FontManager.getRunescapeSmallFont());

			JLabel countLbl = new JLabel(d.getCompleted() + "/" + d.getTotal());
			countLbl.setForeground(d.getCompleted() >= d.getTotal() && d.getTotal() > 0 ? VERIFIED_GREEN : Color.LIGHT_GRAY);
			countLbl.setFont(FontManager.getRunescapeSmallFont());

			row.add(areaLbl, BorderLayout.WEST);
			row.add(countLbl, BorderLayout.EAST);
			diariesContainer.add(row);
			diariesContainer.add(Box.createVerticalStrut(2));
		}
	}

	private void renderCaBreakdown()
	{
		caContainer.removeAll();
		for (RuneProfileData.CaTierProgress tier : currentRuneProfile.getCaTiers())
		{
			JPanel row = new JPanel(new BorderLayout(5, 0));
			row.setBackground(ColorScheme.DARK_GRAY_COLOR);
			row.setBorder(new EmptyBorder(3, 5, 3, 6));
			row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));

			JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
			left.setBackground(ColorScheme.DARK_GRAY_COLOR);
			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(18, 18));
			if (tier.getItemId() > 0)
			{
				applyItemIcon(icon, tier.getItemId(), 18);
			}
			JLabel name = new JLabel(tier.getName());
			name.setFont(FontManager.getRunescapeSmallFont());
			name.setForeground(tier.getColor());
			left.add(icon);
			left.add(name);

			JLabel count = new JLabel(tier.getCompleted() + "/" + tier.getTotal());
			count.setFont(FontManager.getRunescapeSmallFont());
			count.setForeground(tier.getCompleted() >= tier.getTotal() ? VERIFIED_GREEN : Color.WHITE);

			row.add(left, BorderLayout.WEST);
			row.add(count, BorderLayout.EAST);
			caContainer.add(row);
			caContainer.add(Box.createVerticalStrut(2));
		}
	}

	private void renderVerifiedDrops()
	{
		dropsContainer.removeAll();
		for (RuneProfileData.ObtainedDrop drop : currentRuneProfile.getTopDrops())
		{
			JPanel row = new JPanel(new BorderLayout(5, 0));
			row.setBackground(ColorScheme.DARK_GRAY_COLOR);
			row.setBorder(new EmptyBorder(3, 5, 3, 6));
			row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));

			JLabel icon = new JLabel();
			icon.setPreferredSize(new Dimension(20, 20));
			applyItemIcon(icon, drop.getItemId(), 20);

			JLabel name = new JLabel(drop.getQuantity() + "x " + drop.getItemName());
			name.setFont(FontManager.getRunescapeSmallFont());
			name.setForeground(Color.WHITE);

			JLabel val = new JLabel(QuantityFormatter.quantityToStackSize(drop.getTotalValue()));
			val.setFont(FontManager.getRunescapeSmallFont());
			val.setForeground(VERIFIED_GREEN);

			row.setToolTipText("<html><b>" + drop.getItemName() + "</b> (" + drop.getSourcePage() + ")<br>"
				+ "Qty: " + drop.getQuantity() + "<br>"
				+ "GE Value: <b>" + QuantityFormatter.formatNumber(drop.getTotalValue()) + " GP</b></html>");

			row.add(icon, BorderLayout.WEST);
			row.add(name, BorderLayout.CENTER);
			row.add(val, BorderLayout.EAST);
			dropsContainer.add(row);
			dropsContainer.add(Box.createVerticalStrut(2));
		}
	}

	private void renderSkills(boolean viewingSelf)
	{
		skillsGrid.removeAll();
		boolean compareWithMe = compareMeCheck.isSelected() && !viewingSelf && selfResult != null;

		Map<String, HiscoreSkill> skillByEnum = new HashMap<>();
		for (HiscoreSkill hs : HiscoreSkill.values())
		{
			if (hs.getType() == HiscoreSkillType.SKILL)
			{
				skillByEnum.put(hs.name(), hs);
			}
		}

		for (String key : SKILL_ORDER)
		{
			HiscoreSkill hs = skillByEnum.get(key);
			if (hs == null)
			{
				continue;
			}
			Skill s = currentResult.getSkill(hs);
			int level = (s != null && s.getLevel() > 0) ? s.getLevel() : 0;
			long xp = (s != null && s.getExperience() > 0) ? s.getExperience() : 0L;
			if (viewingSelf)
			{
				Integer liveLvl = liveTracker.getLiveSkillLevel(hs.getName());
				if (liveLvl != null && liveLvl > level)
				{
					level = liveLvl;
				}
				Integer liveXp = liveTracker.getLiveSkillXp(hs.getName());
				if (liveXp != null && liveXp > xp)
				{
					xp = liveXp;
				}
			}

			JPanel cell = new JPanel(new BorderLayout(3, 0));
			cell.setBackground(ColorScheme.DARK_GRAY_COLOR);
			cell.setBorder(new EmptyBorder(3, 4, 3, 4));

			JLabel iconLbl = new JLabel();
			iconLbl.setPreferredSize(new Dimension(20, 20));
			applySprite(iconLbl, hs.getSpriteId(), 20);

			int displayLevel = level;
			int virtualLevel = (xp > 0) ? Experience.getLevelForXp((int) Math.min(xp, Integer.MAX_VALUE)) : level;
			if (level >= 99 && virtualLevel > 99)
			{
				displayLevel = virtualLevel;
			}

			String valText = displayLevel > 0 ? String.valueOf(displayLevel) : "--";
			JLabel valLbl = new JLabel(valText, SwingConstants.RIGHT);
			valLbl.setFont(FontManager.getRunescapeSmallFont());
			if (level >= 99)
			{
				valLbl.setForeground(VERIFIED_GREEN);
			}
			else if (level > 0)
			{
				valLbl.setForeground(LOSS_RED);
			}
			else
			{
				valLbl.setForeground(Color.GRAY);
			}

			StringBuilder tip = new StringBuilder("<html><b>").append(hs.getName()).append("</b><br>");
			if (level >= 99 && virtualLevel > 99)
			{
				tip.append("Level: 99 (Virtual: <b>").append(virtualLevel).append("</b>)");
			}
			else
			{
				tip.append("Level: ").append(level > 0 ? level : "--");
			}
			if (xp > 0)
			{
				tip.append("<br>XP: ").append(QuantityFormatter.formatNumber(xp));
				if (xp >= Experience.MAX_SKILL_XP)
				{
					tip.append("<br>Remaining XP: <font color='#50e178'><b>0 (200M Max!)</b></font>");
					tip.append(buildHtmlProgressBar(100, "#50e178"));
				}
				else
				{
					int curLvl = Math.max(1, Math.min(125, displayLevel > 0 ? displayLevel : 1));
					int nextLvl = curLvl + 1;
					int curLvlXp = Experience.getXpForLevel(curLvl);
					int nextLvlXp = (nextLvl <= Experience.MAX_VIRT_LEVEL)
						? Experience.getXpForLevel(nextLvl)
						: Experience.MAX_SKILL_XP;
					long remXp = Math.max(0L, nextLvlXp - xp);
					int span = Math.max(1, nextLvlXp - curLvlXp);
					int pct = (int) Math.max(0, Math.min(99, Math.floor(((xp - curLvlXp) * 100.0) / span)));
					tip.append("<br>Remaining XP (Lvl ").append(nextLvl).append("): <b>")
						.append(QuantityFormatter.formatNumber(remXp)).append("</b> (").append(pct).append("%)");
					String barColor = level >= 99 ? "#50e178" : "#ffffff";
					tip.append(buildHtmlProgressBar(pct, barColor));
				}
			}
			if (s != null && s.getRank() > 0)
			{
				tip.append("<br>Rank: #").append(QuantityFormatter.formatNumber(s.getRank()));
			}

			if (compareWithMe && selfResult != null)
			{
				Skill mySkill = selfResult.getSkill(hs);
				int myLvl = (mySkill != null && mySkill.getLevel() > 0) ? mySkill.getLevel() : 0;
				int diff = myLvl - level;
				if (diff != 0)
				{
					valLbl.setForeground(diff > 0 ? VERIFIED_GREEN : LOSS_RED);
					tip.append("<br>vs You: ").append(diff > 0 ? "+" : "").append(diff);
				}
			}
			tip.append("</html>");
			cell.setToolTipText(tip.toString());

			cell.add(iconLbl, BorderLayout.WEST);
			cell.add(valLbl, BorderLayout.CENTER);
			skillsGrid.add(cell);
		}

		overallLabel.setText("Cmb " + currentAnalytics.getCombatLevel() + " • "
			+ QuantityFormatter.formatNumber(currentAnalytics.getTotalLevel()));
		overallXpLabel.setText(QuantityFormatter.quantityToStackSize(currentAnalytics.getTotalXp()) + " XP");
	}

	private long effectiveProfitFor(AccountAnalytics.BossEntry entry)
	{
		RuneProfileData.BossDropSummary rp = findRpSummary(entry.getName());
		if (rp != null)
		{
			return rp.getTotalValueGp();
		}
		return entry.getEstimatedGp();
	}

	private RuneProfileData.BossDropSummary findRpSummary(String bossName)
	{
		if (currentRuneProfile == null || !currentRuneProfile.isFound())
		{
			return null;
		}
		return currentRuneProfile.getBossDropsByName().get(LiveSessionTracker.normalize(bossName));
	}

	private void renderBosses(boolean viewingSelf)
	{
		bossesContainer.removeAll();
		String filterText = bossFilterField.getText().trim().toLowerCase(Locale.ROOT);
		boolean hideUnranked = hideUnrankedCheck.isSelected();
		boolean groupedMode = groupCheck.isSelected();
		boolean compareWithMe = compareMeCheck.isSelected() && !viewingSelf && selfResult != null;
		String viewMode = (String) viewModeBox.getSelectedItem();
		String sortMode = (String) sortModeBox.getSelectedItem();

		List<AccountAnalytics.BossEntry> filtered = currentAnalytics.getBosses().stream()
			.filter(b -> !hideUnranked || b.getKc() > 0 || b.getCategory() == BossCategory.RAIDS)
			.filter(b -> filterText.isEmpty() || b.getName().toLowerCase(Locale.ROOT).contains(filterText))
			.collect(Collectors.toList());

		if (filtered.isEmpty())
		{
			JLabel empty = new JLabel("No bosses match current filters.");
			empty.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			empty.setFont(FontManager.getRunescapeSmallFont());
			bossesContainer.add(empty);
			return;
		}

		Comparator<AccountAnalytics.BossEntry> comparator = buildBossComparator(sortMode);

		if (!groupedMode)
		{
			filtered.sort(comparator);
			bossesContainer.add(buildBossGrid(filtered, viewMode, compareWithMe));
		}
		else
		{
			Map<BossCategory, List<AccountAnalytics.BossEntry>> grouped = new EnumMap<>(BossCategory.class);
			for (BossCategory cat : BossCategory.values())
			{
				List<AccountAnalytics.BossEntry> catList = filtered.stream()
					.filter(b -> b.getCategory() == cat)
					.sorted(comparator)
					.collect(Collectors.toList());
				if (!catList.isEmpty())
				{
					grouped.put(cat, catList);
				}
			}

			for (Map.Entry<BossCategory, List<AccountAnalytics.BossEntry>> e : grouped.entrySet())
			{
				BossCategory cat = e.getKey();
				List<AccountAnalytics.BossEntry> list = e.getValue();
				boolean collapsed = collapsedCategories.contains(cat);

				long catGp = list.stream().mapToLong(this::effectiveProfitFor).sum();
				long catKc = list.stream().mapToLong(AccountAnalytics.BossEntry::getKc).sum();

				JPanel header = new JPanel(new BorderLayout(4, 0));
				header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
				header.setAlignmentX(Component.LEFT_ALIGNMENT);
				header.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createMatteBorder(0, 3, 0, 0, cat.getAccentColor()),
					new EmptyBorder(4, 6, 4, 6)
				));
				header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
				header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

				JLabel title = new JLabel((collapsed ? "▸ " : "▾ ") + cat.getDisplayName());
				title.setForeground(Color.WHITE);
				title.setFont(FontManager.getRunescapeSmallFont());

				boolean hasRp = currentRuneProfile != null && currentRuneProfile.isFound();
				String rightText = catGp > 0
					? QuantityFormatter.quantityToStackSize(catGp)
					: QuantityFormatter.formatNumber(catKc) + " KC";
				JLabel statLbl = new JLabel(rightText);
				statLbl.setForeground(catGp > 0 ? (hasRp ? VERIFIED_GREEN : PROFIT_GOLD) : cat.getAccentColor());
				statLbl.setFont(FontManager.getRunescapeSmallFont());

				header.setToolTipText(cat.getDisplayName() + ": " + QuantityFormatter.formatNumber(catKc)
					+ " KC • " + QuantityFormatter.quantityToStackSize(catGp) + " GP");
				header.add(title, BorderLayout.WEST);
				header.add(statLbl, BorderLayout.EAST);
				header.addMouseListener(new MouseAdapter()
				{
					@Override
					public void mouseClicked(MouseEvent ev)
					{
						if (collapsedCategories.contains(cat))
						{
							collapsedCategories.remove(cat);
						}
						else
						{
							collapsedCategories.add(cat);
						}
						renderCurrentData();
					}
				});

				bossesContainer.add(header);
				bossesContainer.add(Box.createVerticalStrut(2));

				if (!collapsed)
				{
					bossesContainer.add(buildBossGrid(list, viewMode, compareWithMe));
				}
				bossesContainer.add(Box.createVerticalStrut(6));
			}
		}
	}

	private JPanel buildBossGrid(List<AccountAnalytics.BossEntry> entries, String viewMode, boolean compareWithMe)
	{
		JPanel grid = new JPanel(new GridLayout(0, 2, 3, 3));
		grid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		grid.setBorder(new EmptyBorder(4, 4, 4, 4));
		grid.setAlignmentX(Component.LEFT_ALIGNMENT);
		grid.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

		for (AccountAnalytics.BossEntry entry : entries)
		{
			grid.add(createBossCell(entry, viewMode, compareWithMe));
		}

		if (entries.size() % 2 != 0)
		{
			JPanel filler = new JPanel();
			filler.setBackground(ColorScheme.DARKER_GRAY_COLOR);
			grid.add(filler);
		}

		return grid;
	}

	private JPanel createBossCell(AccountAnalytics.BossEntry entry, String viewMode, boolean compareWithMe)
	{
		JPanel cell = new JPanel(new BorderLayout(3, 0));
		cell.setBackground(ColorScheme.DARK_GRAY_COLOR);
		cell.setBorder(new EmptyBorder(3, 4, 3, 4));

		JLabel iconLbl = new JLabel();
		iconLbl.setPreferredSize(new Dimension(25, 25));
		applySprite(iconLbl, entry.getSkill().getSpriteId(), 25);
		cell.add(iconLbl, BorderLayout.WEST);

		RuneProfileData.BossDropSummary rpSummary = findRpSummary(entry.getName());
		boolean isReal = rpSummary != null;
		long gpValue = isReal ? rpSummary.getTotalValueGp() : entry.getEstimatedGp();

		boolean isDoom = entry.getSkill() == HiscoreSkill.DOOM_OF_MOKHAIOTL;
		String kcFull = entry.getKc() > 0
			? (isDoom ? "Delve " + QuantityFormatter.formatNumber(entry.getKc()) : QuantityFormatter.formatNumber(entry.getKc()))
			: "--";
		String gpText = gpValue > 0
			? QuantityFormatter.quantityToStackSize(gpValue)
			: (entry.getKc() > 0 ? "0 GP" : "--");
		Color gpColor = gpValue > 0 ? (isReal ? VERIFIED_GREEN : PROFIT_GOLD) : Color.GRAY;

		JPanel textStack = new JPanel();
		textStack.setLayout(new BoxLayout(textStack, BoxLayout.Y_AXIS));
		textStack.setBackground(ColorScheme.DARK_GRAY_COLOR);

		if ("GP Only".equals(viewMode))
		{
			JLabel gpLbl = new JLabel(gpText, SwingConstants.RIGHT);
			gpLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
			gpLbl.setFont(FontManager.getRunescapeSmallFont());
			gpLbl.setForeground(gpColor);
			textStack.add(Box.createVerticalGlue());
			textStack.add(gpLbl);
			textStack.add(Box.createVerticalGlue());
		}
		else if ("KC Only".equals(viewMode))
		{
			JLabel kcLbl = new JLabel(kcFull, SwingConstants.RIGHT);
			kcLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
			kcLbl.setFont(FontManager.getRunescapeSmallFont());
			kcLbl.setForeground(entry.getLiveDelta() > 0 ? VERIFIED_GREEN : (entry.getKc() > 0 ? Color.WHITE : Color.GRAY));
			textStack.add(Box.createVerticalGlue());
			textStack.add(kcLbl);
			textStack.add(Box.createVerticalGlue());
		}
		else
		{
			JLabel kcLbl = new JLabel(kcFull, SwingConstants.RIGHT);
			kcLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
			kcLbl.setFont(FontManager.getRunescapeSmallFont());
			kcLbl.setForeground(entry.getLiveDelta() > 0 ? VERIFIED_GREEN : (entry.getKc() > 0 ? Color.WHITE : Color.GRAY));

			JLabel gpLbl = new JLabel(gpText, SwingConstants.RIGHT);
			gpLbl.setAlignmentX(Component.RIGHT_ALIGNMENT);
			gpLbl.setFont(FontManager.getRunescapeSmallFont());
			gpLbl.setForeground(gpColor);

			textStack.add(kcLbl);
			textStack.add(gpLbl);
		}

		cell.add(textStack, BorderLayout.CENTER);

		// Rich HTML tooltip with REAL RuneProfile drops if available!
		StringBuilder tip = new StringBuilder("<html><b>").append(entry.getName()).append("</b><br>");
		if (isDoom)
		{
			tip.append("Delve (Hiscores): <b>").append(entry.getKc() > 0 ? QuantityFormatter.formatNumber(entry.getKc()) : "--").append("</b>");
			tip.append("<br><font color='#aaaaaa'><i>Jagex Hiscores only tracks Wave 8+ delves (not Total Delves)</i></font>");
		}
		else
		{
			tip.append("KC: <b>").append(kcFull).append("</b>");
		}
		if (entry.getLiveDelta() > 0)
		{
			tip.append(" <font color='#50e178'>(+").append(entry.getLiveDelta()).append(" live)</font>");
		}
		if (isReal)
		{
			tip.append("<br>CLog: <b>").append(rpSummary.getObtained()).append("/").append(rpSummary.getTotal()).append("</b>");
			if (rpSummary.getPetName() != null)
			{
				if (rpSummary.getPetQuantity() > 0)
				{
					tip.append("<br>Pet: <b>").append(rpSummary.getPetQuantity())
						.append("x ").append(rpSummary.getPetName()).append("</b>");
				}
				else
				{
					tip.append("<br>Pet: Missing (").append(rpSummary.getPetName()).append(")");
				}
			}
			tip.append("<br>Real Profit: <font color='#50e178'><b>")
				.append(QuantityFormatter.quantityToStackSize(rpSummary.getTotalValueGp()))
				.append(" GP</b></font>");
			int shown = 0;
			for (RuneProfileData.ObtainedDrop d : rpSummary.getDrops())
			{
				if (d.getTotalValue() <= 0 || shown >= 6)
				{
					break;
				}
				tip.append("<br><font color='#50e178'>• ").append(d.getQuantity()).append("x ").append(d.getItemName())
					.append(" (").append(QuantityFormatter.quantityToStackSize(d.getTotalValue())).append(")</font>");
				shown++;
			}

			// Expected profit + expected items & quantities at current KC
			List<RuneProfileData.ObtainedDrop> expectedItems = new ArrayList<>();
			for (RuneProfileData.ObtainedDrop d : rpSummary.getDrops())
			{
				if (d.getUnitPrice() > 0 && BossCategory.expectedQuantity(d.getItemName(), entry.getKc()) > 0)
				{
					expectedItems.add(d);
				}
			}
			if (rpSummary.getMissingDrops() != null)
			{
				for (RuneProfileData.ObtainedDrop m : rpSummary.getMissingDrops())
				{
					if (m.getUnitPrice() > 0 && BossCategory.expectedQuantity(m.getItemName(), entry.getKc()) > 0)
					{
						expectedItems.add(m);
					}
				}
			}
			expectedItems.sort(Comparator.comparingLong(RuneProfileData.ObtainedDrop::getUnitPrice).reversed());

			if (entry.getEstimatedGp() > 0 || !expectedItems.isEmpty())
			{
				if (entry.getEstimatedGp() > 0)
				{
					tip.append("<br>Expected: <font color='#ffd152'><b>")
						.append(QuantityFormatter.quantityToStackSize(entry.getEstimatedGp()))
						.append(" GP</b></font>");
				}
				else
				{
					tip.append("<br><font color='#ffd152'><b>Expected Items:</b></font>");
				}
				int expShown = 0;
				for (RuneProfileData.ObtainedDrop item : expectedItems)
				{
					if (expShown >= 6)
					{
						break;
					}
					double expQty = BossCategory.expectedQuantity(item.getItemName(), entry.getKc());
					int expCount = (expQty >= 0.5) ? (int) Math.round(expQty) : 0;
					boolean missing = item.getQuantity() <= 0;
					if (expCount < 1 && !missing)
					{
						continue;
					}
					String color = missing ? "#ff9e64" : "#ffd152";
					tip.append("<br><font color='").append(color).append("'>• ").append(item.getItemName());
					if (expCount >= 1)
					{
						tip.append(" - ").append(expCount).append("x");
					}
					if (missing)
					{
						tip.append(" (Missing)");
					}
					tip.append("</font>");
					expShown++;
				}
			}
		}
		else if (entry.getEstimatedGp() > 0)
		{
			tip.append("<br>Expected: <font color='#ffd152'><b>")
				.append(QuantityFormatter.quantityToStackSize(entry.getEstimatedGp()))
				.append(" GP</b></font> (~")
				.append(QuantityFormatter.quantityToStackSize(entry.getAvgGpPerKill()))
				.append("/kc)");
		}
		if (entry.getRank() > 0)
		{
			tip.append("<br>Rank: #").append(QuantityFormatter.formatNumber(entry.getRank()));
		}

		if (compareWithMe && selfResult != null)
		{
			Skill selfSkill = selfResult.getSkill(entry.getSkill());
			long myKc = (selfSkill != null && selfSkill.getLevel() > 0) ? selfSkill.getLevel() : 0L;
			Long myLive = liveTracker.getLiveBossKc().get(LiveSessionTracker.normalize(entry.getName()));
			if (myLive != null)
			{
				myKc = Math.max(myKc, myLive);
			}
			long diff = myKc - entry.getKc();
			String colorHex = diff > 0 ? "#50e178" : (diff < 0 ? "#ff6464" : "#aaaaaa");
			tip.append("<br>vs You: <font color='").append(colorHex).append("'><b>")
				.append(diff >= 0 ? "+" : "").append(QuantityFormatter.formatNumber(diff))
				.append(" KC</b></font>");
			if (diff > 0)
			{
				cell.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createMatteBorder(0, 0, 2, 0, VERIFIED_GREEN),
					new EmptyBorder(4, 5, 2, 6)
				));
			}
			else if (diff < 0)
			{
				cell.setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createMatteBorder(0, 0, 2, 0, LOSS_RED),
					new EmptyBorder(4, 5, 2, 6)
				));
			}
		}

		tip.append("</html>");
		cell.setToolTipText(tip.toString());
		return cell;
	}

	private Comparator<AccountAnalytics.BossEntry> buildBossComparator(String sortMode)
	{
		if ("Sort: KC".equals(sortMode))
		{
			return Comparator.comparingLong(AccountAnalytics.BossEntry::getKc).reversed()
				.thenComparing(AccountAnalytics.BossEntry::getName);
		}
		if ("Sort: A-Z".equals(sortMode))
		{
			return Comparator.comparing(AccountAnalytics.BossEntry::getName);
		}
		return Comparator.comparingLong(this::effectiveProfitFor).reversed()
			.thenComparing(Comparator.comparingLong(AccountAnalytics.BossEntry::getKc).reversed())
			.thenComparing(AccountAnalytics.BossEntry::getName);
	}

	private void applySprite(JLabel label, int spriteId, int size)
	{
		if (spriteId <= 0)
		{
			return;
		}
		String cacheKey = "sp_" + spriteId + "_" + size;
		ImageIcon cached = iconCache.get(cacheKey);
		if (cached != null)
		{
			label.setIcon(cached);
			return;
		}

		spriteManager.getSpriteAsync(spriteId, 0, img -> {
			if (img == null)
			{
				return;
			}
			ImageIcon scaled = scaleToIcon(img, size);
			iconCache.put(cacheKey, scaled);
			SwingUtilities.invokeLater(() -> label.setIcon(scaled));
		});
	}

	private void applyItemIcon(JLabel label, int itemId, int size)
	{
		if (itemId <= 0)
		{
			return;
		}
		String cacheKey = "it_" + itemId + "_" + size;
		ImageIcon cached = iconCache.get(cacheKey);
		if (cached != null)
		{
			label.setIcon(cached);
			return;
		}

		AsyncBufferedImage img = itemManager.getImage(itemId);
		if (img != null)
		{
			img.onLoaded(() -> {
				ImageIcon scaled = scaleToIcon(img, size);
				iconCache.put(cacheKey, scaled);
				SwingUtilities.invokeLater(() -> label.setIcon(scaled));
			});
			ImageIcon initial = scaleToIcon(img, size);
			label.setIcon(initial);
		}
	}

	private static String buildHtmlProgressBar(int pct, String fillHex)
	{
		int clamped = Math.max(0, Math.min(100, pct));
		int totalWidth = 96;
		int filled = (int) Math.round((clamped / 100.0) * totalWidth);
		int empty = totalWidth - filled;
		StringBuilder sb = new StringBuilder("<table cellspacing='0' cellpadding='0' style='margin-top:2px; border:1px solid #000000; font-size:1px; line-height:1px;'><tr>");
		if (filled > 0)
		{
			sb.append("<td width='").append(filled).append("' height='3' bgcolor='").append(fillHex).append("' style='font-size:1px; line-height:1px;'></td>");
		}
		if (empty > 0)
		{
			sb.append("<td width='").append(empty).append("' height='3' bgcolor='#3a3a3f' style='font-size:1px; line-height:1px;'></td>");
		}
		sb.append("</tr></table>");
		return sb.toString();
	}

	private static ImageIcon scaleToIcon(BufferedImage img, int maxSize)
	{
		int w = img.getWidth();
		int h = img.getHeight();
		if (w <= 0 || h <= 0)
		{
			return new ImageIcon(img);
		}
		if (w <= maxSize && h <= maxSize)
		{
			return new ImageIcon(img);
		}
		double scale = Math.min((double) maxSize / w, (double) maxSize / h);
		int nw = Math.max(1, (int) Math.round(w * scale));
		int nh = Math.max(1, (int) Math.round(h * scale));
		Image resized = img.getScaledInstance(nw, nh, Image.SCALE_SMOOTH);
		return new ImageIcon(resized);
	}

	private static class ScrollablePanel extends JPanel implements Scrollable
	{
		@Override
		public Dimension getPreferredScrollableViewportSize()
		{
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
		{
			return 64;
		}

		@Override
		public boolean getScrollableTracksViewportWidth()
		{
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight()
		{
			return false;
		}
	}

	private static class EndpointItem
	{
		private final String label;
		private final HiscoreEndpoint endpoint;

		private EndpointItem(String label, HiscoreEndpoint endpoint)
		{
			this.label = label;
			this.endpoint = endpoint;
		}

		@Override
		public String toString()
		{
			return label;
		}
	}
}
