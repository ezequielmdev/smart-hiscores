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
