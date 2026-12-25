package com.smarthiscores;

import java.awt.Color;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum BossCategory
{
	RAIDS("Raids", new Color(179, 102, 255)),
	ENDGAME("Endgame & Challenges", new Color(255, 92, 92)),
	DT2("Desert Treasure II", new Color(255, 174, 66)),
	GOD_WARS("God Wars Dungeon", new Color(92, 184, 255)),
	WILDERNESS("Wilderness", new Color(235, 87, 87)),
	SLAYER("Slayer Bosses", new Color(111, 207, 151)),
	OTHER("Other Bosses", new Color(180, 180, 180));

	private final String displayName;
	private final Color accentColor;

	@Getter
	@AllArgsConstructor
	public static class BossMeta
	{
		private final BossCategory category;
		/** Estimated average GP value per kill (Wiki/GE ballpark). */
		private final long avgGpPerKill;
		/** Estimated kills per hour for EHB calculation. */
		private final double killsPerHour;
	}

	private static final Map<String, BossMeta> META_BY_NAME = new HashMap<>();
	/** Approximate 1/N kill drop rate for major boss/raid uniques (used to show expected qty at current KC). */
	private static final Map<String, Double> DROP_RATE_DENOM = new HashMap<>();

	static
	{
		// CoX (~1/30 purple avg)
		dr("twisted bow", 1035.0);
		dr("elder maul", 1035.0);
		dr("kodai insignia", 1035.0);
		dr("dragon claws", 690.0);
		dr("ancestral hat", 690.0);
		dr("ancestral robe top", 690.0);
		dr("ancestral robe bottom", 690.0);
		dr("dinh's bulwark", 690.0);
		dr("dragon hunter crossbow", 518.0);
		dr("twisted buckler", 518.0);
		dr("dexterous prayer scroll", 104.0);
		dr("arcane prayer scroll", 104.0);

		// ToB
		dr("scythe of vitur (uncharged)", 173.0);
		dr("ghrazi rapier", 86.0);
		dr("sanguinesti staff (uncharged)", 86.0);
		dr("justiciar faceguard", 86.0);
		dr("justiciar chestguard", 86.0);
		dr("justiciar legguards", 86.0);
		dr("avernic defender hilt", 43.0);

		// ToA
		dr("tumeken's shadow (uncharged)", 300.0);
		dr("masori mask", 150.0);
		dr("masori body", 150.0);
		dr("masori chaps", 150.0);
		dr("elidinis' ward", 100.0);
		dr("osmumten's fang", 43.0);
		dr("lightbearer", 43.0);

		// Endgame & DT2 & Popular Bosses
		dr("torva full helm (damaged)", 258.0);
		dr("torva platebody (damaged)", 258.0);
		dr("torva platelegs (damaged)", 258.0);
		dr("zaryte vambraces", 172.0);
		dr("nihil horn", 258.0);
		dr("ancient hilt", 516.0);
		dr("enhanced crystal weapon seed", 400.0);
		dr("crystal armour seed", 50.0);
		dr("inquisitor's great helm", 500.0);
		dr("inquisitor's hauberk", 500.0);
		dr("inquisitor's plateskirt", 500.0);
		dr("inquisitor's mace", 1000.0);
		dr("harmonised orb", 900.0);
		dr("volatile orb", 900.0);
		dr("eldritch orb", 900.0);
		dr("nightmare staff", 300.0);
		dr("elysian sigil", 4095.0);
		dr("arcane sigil", 1365.0);
		dr("spectral sigil", 1365.0);
		dr("ultor vestige", 1088.0);
		dr("magus vestige", 720.0);
		dr("venator vestige", 768.0);
		dr("bellator vestige", 512.0);
		dr("executioner's axe head", 1088.0);
		dr("eye of the duke", 720.0);
		dr("leviathan's lure", 768.0);
		dr("siren's staff", 512.0);
		dr("chromium ingot", 362.0);
		dr("virtus mask", 2500.0);
		dr("virtus robe top", 2500.0);
		dr("virtus robe bottom", 2500.0);
		dr("soulreaper axe", 1088.0);
		dr("bludgeon spine", 206.0);
		dr("bludgeon claw", 206.0);
		dr("bludgeon axon", 206.0);
		dr("hydra's claw", 1001.0);
		dr("hydra leather", 514.0);
		dr("hydra's eye", 181.0);
		dr("hydra's fang", 181.0);
		dr("hydra's heart", 181.0);
		dr("noxious point", 200.0);
		dr("noxious blade", 200.0);
		dr("noxious pommel", 200.0);
		dr("dragon warhammer", 3000.0);
		dr("bandos chestplate", 381.0);
		dr("bandos tassets", 381.0);
		dr("bandos hilt", 508.0);
		dr("armadyl helmet", 381.0);
		dr("armadyl chestplate", 381.0);
		dr("armadyl chainskirt", 381.0);
		dr("armadyl hilt", 508.0);
		dr("armadyl crossbow", 508.0);
		dr("saradomin hilt", 508.0);
		dr("zamorakian spear", 127.0);
		dr("staff of the dead", 508.0);
		dr("zamorak hilt", 508.0);
		dr("primordial crystal", 512.0);
		dr("pegasian crystal", 512.0);
		dr("eternal crystal", 512.0);
		dr("imbued heart", 350.0);
		dr("tanzanite fang", 512.0);
		dr("magic fang", 512.0);
		dr("serpentine visage", 512.0);
		dr("skeletal visage", 5000.0);
		dr("draconic visage", 5000.0);
		dr("venator shard", 100.0);
		dr("voidwaker blade", 360.0);
		dr("voidwaker gem", 360.0);
		dr("voidwaker hilt", 360.0);
		dr("nox halberd", 600.0);
		dr("araxxor's fang", 600.0);
		dr("avernic treads", 100.0);
		dr("eye of ayak (uncharged)", 100.0);
		dr("mokhaiotl cloth", 80.0);
		dr("oathplate helm", 300.0);
		dr("oathplate chest", 300.0);
		dr("oathplate legs", 300.0);
	}

	private static void dr(String itemName, double denom)
	{
		DROP_RATE_DENOM.put(itemName.toLowerCase(Locale.ROOT), denom);
	}

	/**
	 * Returns expected quantity of a unique item at the given KC, or -1 if drop rate is unknown.
	 */
	public static double expectedQuantity(String itemName, long kc)
	{
		if (itemName == null || kc <= 0)
		{
			return -1.0;
		}
		Double denom = DROP_RATE_DENOM.get(itemName.toLowerCase(Locale.ROOT).trim());
		if (denom == null || denom <= 0)
		{
			return -1.0;
		}
		return kc / denom;
	}

	static
	{
		// Raids
		put("chambers of xeric", RAIDS, 1_900_000L, 2.8);
		put("chambers of xeric: challenge mode", RAIDS, 2_800_000L, 2.0);
		put("theatre of blood", RAIDS, 2_600_000L, 2.8);
		put("theatre of blood: hard mode", RAIDS, 3_400_000L, 2.2);
		put("tombs of amascut", RAIDS, 1_500_000L, 2.5);
		put("tombs of amascut: expert mode", RAIDS, 3_200_000L, 2.2);
		put("the fractured archive", RAIDS, 2_500_000L, 2.5);

		// Endgame & Challenges
		put("tzkal-zuk", ENDGAME, 0L, 0.9);
		put("tztok-jad", ENDGAME, 0L, 2.0);
		put("sol heredit", ENDGAME, 3_500_000L, 2.5);
		put("nex", ENDGAME, 2_200_000L, 12.0);
		put("nightmare", ENDGAME, 1_100_000L, 10.0);
		put("phosanis nightmare", ENDGAME, 1_800_000L, 7.5);
		put("phosani's nightmare", ENDGAME, 1_800_000L, 7.5);
		put("corporeal beast", ENDGAME, 450_000L, 25.0);
		put("the corrupted gauntlet", ENDGAME, 450_000L, 6.5);
		put("the gauntlet", ENDGAME, 180_000L, 8.0);
		put("yama", ENDGAME, 1_400_000L, 15.0);
		put("doom of mokhaiotl", ENDGAME, 1_500_000L, 18.0);

		// Desert Treasure II
		put("vardorvis", DT2, 320_000L, 30.0);
		put("duke sucellus", DT2, 340_000L, 26.0);
		put("the leviathan", DT2, 350_000L, 25.0);
		put("the whisperer", DT2, 420_000L, 20.0);

		// God Wars Dungeon
		put("commander zilyana", GOD_WARS, 260_000L, 28.0);
		put("general graardor", GOD_WARS, 280_000L, 28.0);
		put("kree'arra", GOD_WARS, 350_000L, 24.0);
		put("k'ril tsutsaroth", GOD_WARS, 210_000L, 28.0);

		// Wilderness
		put("callisto", WILDERNESS, 220_000L, 35.0);
		put("artio", WILDERNESS, 160_000L, 40.0);
		put("venenatis", WILDERNESS, 240_000L, 35.0);
		put("spindel", WILDERNESS, 170_000L, 40.0);
		put("vet'ion", WILDERNESS, 260_000L, 32.0);
		put("calvar'ion", WILDERNESS, 180_000L, 40.0);
		put("chaos elemental", WILDERNESS, 45_000L, 45.0);
		put("chaos fanatic", WILDERNESS, 25_000L, 55.0);
		put("crazy archaeologist", WILDERNESS, 25_000L, 55.0);
		put("scorpia", WILDERNESS, 35_000L, 55.0);
		put("king black dragon", WILDERNESS, 30_000L, 65.0);

		// Slayer Bosses
		put("abyssal sire", SLAYER, 160_000L, 32.0);
		put("alchemical hydra", SLAYER, 210_000L, 28.0);
		put("araxxor", SLAYER, 310_000L, 35.0);
		put("cerberus", SLAYER, 165_000L, 48.0);
		put("grotesque guardians", SLAYER, 75_000L, 32.0);
		put("kraken", SLAYER, 32_000L, 75.0);
		put("thermonuclear smoke devil", SLAYER, 35_000L, 85.0);

		// Popular Other Bosses
		put("vorkath", OTHER, 145_000L, 30.0);
		put("zulrah", OTHER, 130_000L, 32.0);
		put("phantom muspah", OTHER, 220_000L, 24.0);
		put("dagannoth rex", OTHER, 85_000L, 60.0);
		put("dagannoth prime", OTHER, 65_000L, 60.0);
		put("dagannoth supreme", OTHER, 110_000L, 60.0);
		put("kalphite queen", OTHER, 85_000L, 30.0);
		put("giant mole", OTHER, 35_000L, 75.0);
		put("barrows chests", OTHER, 65_000L, 18.0);
		put("lunar chests", OTHER, 180_000L, 14.0);
		put("sarachnis", OTHER, 45_000L, 55.0);
		put("skotizo", OTHER, 130_000L, 45.0);
		put("zalcano", OTHER, 110_000L, 20.0);
		put("wintertodt", OTHER, 25_000L, 12.0);
		put("tempoross", OTHER, 30_000L, 12.0);
		put("scurrius", OTHER, 18_000L, 60.0);
		put("the hueycoatl", OTHER, 120_000L, 20.0);
		put("amoxliatl", OTHER, 60_000L, 50.0);
		put("the royal titans", OTHER, 95_000L, 30.0);
		put("obor", OTHER, 30_000L, 50.0);
		put("bryophyta", OTHER, 120_000L, 45.0);
		put("mimic", OTHER, 500_000L, 30.0);
		put("hespori", OTHER, 90_000L, 40.0);
		put("deranged archaeologist", OTHER, 20_000L, 55.0);
	}

	private static void put(String name, BossCategory category, long avgGp, double kph)
	{
		META_BY_NAME.put(name.toLowerCase(Locale.ROOT), new BossMeta(category, avgGp, kph));
	}

	public static BossMeta lookup(String bossName)
	{
		if (bossName == null)
		{
			return new BossMeta(OTHER, 50_000L, 35.0);
		}
		String key = bossName.toLowerCase(Locale.ROOT).trim();
		BossMeta meta = META_BY_NAME.get(key);
		if (meta != null)
		{
			return meta;
		}
		if (key.contains("chambers of xeric")
			|| key.contains("theatre of blood")
			|| key.contains("tombs of amascut")
			|| key.contains("fractured archive"))
		{
			return new BossMeta(RAIDS, 2_000_000L, 2.5);
		}
		return new BossMeta(OTHER, 50_000L, 35.0);
	}
}
