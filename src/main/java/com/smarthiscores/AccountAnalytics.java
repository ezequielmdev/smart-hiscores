package com.smarthiscores;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;
import net.runelite.api.Experience;
import net.runelite.client.hiscore.HiscoreResult;
import net.runelite.client.hiscore.HiscoreSkill;
import net.runelite.client.hiscore.HiscoreSkillType;
import net.runelite.client.hiscore.Skill;

@Getter
@Builder
public class AccountAnalytics
{
	private final int raidsScore;
	private final int endgameScore;
	private final int bossingScore;
	private final int skillingScore;
	private final int cluesScore;

	private final String tierName;
	private final Color tierColor;
	private final String archetype;

	private final long totalBossKc;
	private final double estimatedEhb;
	private final double estimatedEhp;
	private final double estimatedTimeToMax;
	private final long estimatedBossGp;
	private final int combatLevel;
	private final int totalLevel;
	private final long totalXp;

	private final String topBossName;
	private final long topBossKc;
	private final double topBossConcentrationPct;

	@Getter
	@Builder
	public static class BossEntry
	{
		private final HiscoreSkill skill;
		private final String name;
		private final long kc;
		private final int rank;
		private final BossCategory category;
		private final long liveDelta;
		private final long avgGpPerKill;
		private final long estimatedGp;
		private final double estimatedHours;
	}

	private final List<BossEntry> bosses;

	public static AccountAnalytics compute(
		HiscoreResult result,
		Map<String, Long> liveKcOverrides,
		Map<String, Long> liveSessionDeltas)
	{
		long totalBossKc = 0;
		long raidKc = 0;
		long endgameKc = 0;
		long clueCount = 0;
		double estimatedEhb = 0.0;
		long estimatedBossGp = 0L;

		List<BossEntry> bosses = new ArrayList<>();

		for (HiscoreSkill hs : HiscoreSkill.values())
		{
			if (hs.getType() == HiscoreSkillType.BOSS)
			{
				Skill s = result.getSkill(hs);
				long baseKc = (s != null && s.getLevel() > 0) ? s.getLevel() : 0L;
				int rank = (s != null) ? s.getRank() : -1;

				String norm = LiveSessionTracker.normalize(hs.getName());
				long kc = baseKc;
				if (liveKcOverrides != null && liveKcOverrides.containsKey(norm))
				{
					kc = Math.max(baseKc, liveKcOverrides.get(norm));
				}
				long delta = (liveSessionDeltas != null) ? liveSessionDeltas.getOrDefault(norm, 0L) : 0L;

				BossCategory.BossMeta meta = BossCategory.lookup(hs.getName());
				long bossGp = kc > 0 ? kc * meta.getAvgGpPerKill() : 0L;
				double bossHrs = (kc > 0 && meta.getKillsPerHour() > 0) ? (kc / meta.getKillsPerHour()) : 0.0;
				bosses.add(BossEntry.builder()
					.skill(hs)
					.name(hs.getName())
					.kc(kc)
					.rank(rank)
					.category(meta.getCategory())
					.liveDelta(delta)
					.avgGpPerKill(meta.getAvgGpPerKill())
					.estimatedGp(bossGp)
					.estimatedHours(bossHrs)
					.build());

				if (kc > 0)
				{
					totalBossKc += kc;
					estimatedBossGp += bossGp;
					estimatedEhb += bossHrs;
					if (meta.getCategory() == BossCategory.RAIDS)
					{
						raidKc += kc;
					}
					else if (meta.getCategory() == BossCategory.ENDGAME || meta.getCategory() == BossCategory.DT2)
					{
						endgameKc += kc;
					}
				}
			}
			else if (hs.getType() == HiscoreSkillType.ACTIVITY && hs.getName().toLowerCase().contains("clue scrolls (all)"))
			{
				Skill s = result.getSkill(hs);
				if (s != null && s.getLevel() > 0)
				{
					clueCount = s.getLevel();
				}
			}
		}

		Skill overall = result.getSkill(HiscoreSkill.OVERALL);
		int totalLevel = (overall != null && overall.getLevel() > 0) ? overall.getLevel() : 0;
		long totalXp = (overall != null && overall.getExperience() > 0) ? overall.getExperience() : 0L;

		int combatLevel = Experience.getCombatLevel(
			skillLevelOrDefault(result, HiscoreSkill.ATTACK, 1),
			skillLevelOrDefault(result, HiscoreSkill.STRENGTH, 1),
			skillLevelOrDefault(result, HiscoreSkill.DEFENCE, 1),
			skillLevelOrDefault(result, HiscoreSkill.HITPOINTS, 10),
			skillLevelOrDefault(result, HiscoreSkill.MAGIC, 1),
			skillLevelOrDefault(result, HiscoreSkill.RANGED, 1),
			skillLevelOrDefault(result, HiscoreSkill.PRAYER, 1)
		);

		// Local fallback EHP & Time to Max (when Wise Old Man API is off or account not tracked)
		double estimatedEhp = 0.0;
		double estimatedTimeToMax = 0.0;
		final long LVL_99_XP = 13_034_431L;
		for (HiscoreSkill hs : HiscoreSkill.values())
		{
			if (hs.getType() != HiscoreSkillType.SKILL)
			{
				continue;
			}
			Skill s = result.getSkill(hs);
			long xp = (s != null && s.getExperience() > 0) ? s.getExperience() : 0L;
			double rate = skillXpPerHour(hs.name());
			estimatedEhp += xp / rate;
			if (xp < LVL_99_XP)
			{
				estimatedTimeToMax += (LVL_99_XP - xp) / rate;
			}
		}

		// Normalized 0..100 pillar scores using smooth log/sqrt scaling (24 skills * 99 = 2376)
		int raidsScore = scaleScore(raidKc, 500.0);
		int endgameScore = scaleScore(endgameKc, 350.0);
		int bossingScore = scaleScore(totalBossKc, 6000.0);
		int skillingScore = Math.min(100, (int) Math.round((totalLevel / 2376.0) * 85.0 + Math.min(15.0, (totalXp / 500_000_000.0) * 15.0)));
		int cluesScore = scaleScore(clueCount, 600.0);

		int composite = (int) Math.round(
			raidsScore * 0.28 +
			endgameScore * 0.24 +
			bossingScore * 0.22 +
			skillingScore * 0.18 +
			cluesScore * 0.08
		);

		String tierName;
		Color tierColor;
		if (composite >= 88)
		{
			tierName = "GRANDMASTER";
			tierColor = new Color(255, 85, 85);
		}
		else if (composite >= 74)
		{
			tierName = "MASTER";
			tierColor = new Color(195, 110, 255);
		}
		else if (composite >= 58)
		{
			tierName = "DIAMOND";
			tierColor = new Color(92, 200, 255);
		}
		else if (composite >= 42)
		{
			tierName = "GOLD";
			tierColor = new Color(255, 204, 77);
		}
		else if (composite >= 24)
		{
			tierName = "SILVER";
			tierColor = new Color(190, 200, 210);
		}
		else
		{
			tierName = "BRONZE";
			tierColor = new Color(205, 127, 50);
		}

		String archetype = determineArchetype(raidsScore, endgameScore, bossingScore, skillingScore, cluesScore, totalLevel);

		BossEntry topBoss = bosses.stream()
			.max(Comparator.comparingLong(BossEntry::getKc))
			.orElse(null);

		String topBossName = (topBoss != null && topBoss.getKc() > 0) ? topBoss.getName() : "None";
		long topBossKc = (topBoss != null) ? topBoss.getKc() : 0L;
		double concentrationPct = (totalBossKc > 0) ? (topBossKc * 100.0) / totalBossKc : 0.0;

		return AccountAnalytics.builder()
			.raidsScore(raidsScore)
			.endgameScore(endgameScore)
			.bossingScore(bossingScore)
			.skillingScore(skillingScore)
			.cluesScore(cluesScore)
			.tierName(tierName)
			.tierColor(tierColor)
			.archetype(archetype)
			.totalBossKc(totalBossKc)
			.estimatedEhb(estimatedEhb)
			.estimatedEhp(estimatedEhp)
			.estimatedTimeToMax(estimatedTimeToMax)
			.estimatedBossGp(estimatedBossGp)
			.combatLevel(combatLevel)
			.totalLevel(totalLevel)
			.totalXp(totalXp)
			.topBossName(topBossName)
			.topBossKc(topBossKc)
			.topBossConcentrationPct(concentrationPct)
			.bosses(bosses)
			.build();
	}

	private static int skillLevelOrDefault(HiscoreResult result, HiscoreSkill skill, int def)
	{
		Skill s = result.getSkill(skill);
		return (s != null && s.getLevel() > 0) ? s.getLevel() : def;
	}

	private static int scaleScore(long value, double referenceMax)
	{
		if (value <= 0)
		{
			return 0;
		}
		double normalized = Math.log1p(value) / Math.log1p(referenceMax);
		return (int) Math.min(100, Math.round(normalized * 100.0));
	}

	private static String determineArchetype(int raids, int endgame, int bossing, int skilling, int clues, int totalLevel)
	{
		if (totalLevel >= 2376 && raids >= 70)
		{
			return "Maxed Raider";
		}
		if (raids >= 70 && raids >= skilling)
		{
			return "Raid Veteran";
		}
		if (endgame >= 65)
		{
			return "Endgame PvMer";
		}
		if (skilling >= 75 && bossing < 40)
		{
			return "Dedicated Skiller";
		}
		if (clues >= 65 && clues >= raids)
		{
			return "Clue Hunter";
		}
		if (bossing >= 55)
		{
			return "Boss Grinder";
		}
		if (skilling >= 50 && bossing >= 30)
		{
			return "Balanced Main";
		}
		return "Rising Adventurer";
	}

	private static double skillXpPerHour(String skillEnumName)
	{
		switch (skillEnumName)
		{
			case "ATTACK":
			case "STRENGTH":
			case "DEFENCE":
			case "HITPOINTS":
				return 130_000.0;
			case "RANGED":
				return 400_000.0;
			case "MAGIC":
				return 280_000.0;
			case "PRAYER":
				return 650_000.0;
			case "COOKING":
				return 450_000.0;
			case "FLETCHING":
				return 800_000.0;
			case "FIREMAKING":
				return 350_000.0;
			case "CRAFTING":
				return 320_000.0;
			case "SMITHING":
				return 320_000.0;
			case "HERBLORE":
				return 350_000.0;
			case "CONSTRUCTION":
				return 650_000.0;
			case "FARMING":
				return 600_000.0;
			case "THIEVING":
				return 240_000.0;
			case "HUNTER":
				return 170_000.0;
			case "FISHING":
				return 100_000.0;
			case "MINING":
				return 95_000.0;
			case "WOODCUTTING":
				return 120_000.0;
			case "AGILITY":
				return 75_000.0;
			case "RUNECRAFT":
				return 90_000.0;
			case "SLAYER":
				return 70_000.0;
			case "SAILING":
				return 120_000.0;
			default:
				return 120_000.0;
		}
	}
}
