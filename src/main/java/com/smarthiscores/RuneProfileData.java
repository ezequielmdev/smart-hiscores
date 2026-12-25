package com.smarthiscores;

import java.awt.Color;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Getter;
import net.runelite.api.gameval.ItemID;

@Getter
@Builder
public class RuneProfileData
{
	private final boolean found;

	// Official exact-case username & Clan / Account Type from RuneProfile
	private final String username;
	private final String accountTypeKey;
	private final String accountTypeName;
	private final String clanName;
	private final String clanTitle;

	// Collection Log
	private final int clogObtained;
	private final int clogTotal;
	private final long totalVerifiedBossGp;
	private final long totalVerifiedAllGp;
	private final Map<String, BossDropSummary> bossDropsByName;
	private final List<ObtainedDrop> topDrops;

	// Pets (from All Pets page in Collection Log)
	private final int petsObtained;
	private final int petsTotal;
	private final List<ObtainedDrop> pets;

	// Quests & Achievement Diaries
	private final int questsCompleted;
	private final int questsTotal;
	private final int questPointsEarned;
	private final int questPointsTotal;
	private final int diariesCompleted;
	private final int diariesTotal;
	private final List<DiaryProgress> diaries;

	// Combat Achievements
	private final boolean caFound;
	private final int caCompleted;
	private final int caTotal;
	private final int caPoints;
	private final String caTierName;
	private final int caTierItemId;
	private final Color caTierColor;
	private final List<CaTierProgress> caTiers;

	// Latest Activity (Drop & CA)
	private final LatestDrop latestDrop;
	private final LatestCa latestCa;

	@Getter
	@Builder
	public static class ObtainedDrop
	{
		private final int itemId;
		private final String itemName;
		private final int quantity;
		private final long unitPrice;
		private final long totalValue;
		private final String sourcePage;
	}

	@Getter
	@Builder
	public static class BossDropSummary
	{
		private final String pageName;
		private final int obtained;
		private final int total;
		private final long totalValueGp;
		private final String petName;
		private final int petQuantity;
		private final List<ObtainedDrop> drops;
		private final List<ObtainedDrop> missingDrops;
	}

	@Getter
	@Builder
	public static class CaTierProgress
	{
		private final int id;
		private final String name;
		private final int completed;
		private final int total;
		private final int itemId;
		private final Color color;
	}

	@Getter
	@Builder
	public static class DiaryProgress
	{
		private final String area;
		private final int completed;
		private final int total;
	}

	@Getter
	@Builder
	public static class LatestDrop
	{
		private final int itemId;
		private final String itemName;
		private final long valueGp;
		private final String dateText;
	}

	@Getter
	@Builder
	public static class LatestCa
	{
		private final String taskName;
		private final String tierName;
		private final int tierItemId;
		private final Color tierColor;
		private final String dateText;
	}

	public static RuneProfileData notFound()
	{
		return RuneProfileData.builder()
			.found(false)
			.caFound(false)
			.bossDropsByName(Collections.emptyMap())
			.topDrops(Collections.emptyList())
			.pets(Collections.emptyList())
			.diaries(Collections.emptyList())
			.caTiers(Collections.emptyList())
			.caTierName("Unranked")
			.caTierItemId(-1)
			.caTierColor(Color.GRAY)
			.build();
	}

	public static int tierIdByName(String tierName)
	{
		if (tierName == null)
		{
			return 0;
		}
		switch (tierName.trim().toLowerCase())
		{
			case "easy":
				return 1;
			case "medium":
				return 2;
			case "hard":
				return 3;
			case "elite":
				return 4;
			case "master":
				return 5;
			case "grandmaster":
				return 6;
			default:
				return 0;
		}
	}

	public static int tierItemIdFor(int tierId)
	{
		switch (tierId)
		{
			case 1:
				return ItemID.CA_OFFHAND_EASY;
			case 2:
				return ItemID.CA_OFFHAND_MEDIUM;
			case 3:
				return ItemID.CA_OFFHAND_HARD;
			case 4:
				return ItemID.CA_OFFHAND_ELITE;
			case 5:
				return ItemID.CA_OFFHAND_MASTER;
			case 6:
				return ItemID.CA_OFFHAND_GRANDMASTER;
			default:
				return -1;
		}
	}

	public static Color tierColorFor(int tierId)
	{
		switch (tierId)
		{
			case 1:
				return new Color(160, 120, 80);
			case 2:
				return new Color(145, 195, 130);
			case 3:
				return new Color(100, 180, 255);
			case 4:
				return new Color(185, 110, 255);
			case 5:
				return new Color(255, 175, 65);
			case 6:
				return new Color(255, 85, 85);
			default:
				return Color.GRAY;
		}
	}
}
