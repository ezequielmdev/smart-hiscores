package com.smarthiscores;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("smarthiscores")
public interface SmartHiscoresConfig extends Config
{
	@ConfigItem(
		keyName = "enableRuneProfileApi",
		name = "Enable RuneProfile API (Real Drops & CA)",
		description = "Fetch real Collection Log drops and Combat Achievements (X/655) from api.runeprofile.com",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 0
	)
	default boolean enableRuneProfileApi()
	{
		return false;
	}

	@ConfigItem(
		keyName = "enableWiseOldManApi",
		name = "Enable Wise Old Man API (EHB, EHP & TTM)",
		description = "Fetch EHB, EHP, and Time to Max from api.wiseoldman.net",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 1
	)
	default boolean enableWiseOldManApi()
	{
		return false;
	}

	@ConfigItem(
		keyName = "hideUnrankedByDefault",
		name = "Hide unranked bosses",
		description = "Hide bosses with '--' (0 KC) by default in the Smart Hiscores panel",
		position = 2
	)
	default boolean hideUnrankedByDefault()
	{
		return false;
	}

	@ConfigItem(
		keyName = "sortByKcByDefault",
		name = "Sort bosses by highest KC",
		description = "Sort bosses by highest kill count instead of grouped categories by default",
		position = 2
	)
	default boolean sortByKcByDefault()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showRadarChart",
		name = "Show Account Progress bars",
		description = "Display the real OSRS Account Progress bars (Max Cape, CA, CLog, Pets, Quests, Diaries)",
		position = 3
	)
	default boolean showRadarChart()
	{
		return true;
	}

	@ConfigItem(
		keyName = "playerOption",
		name = "Show 'Smart Lookup' menu",
		description = "Add 'Smart Lookup' to right-click menus on players, friends, clan, CC, and chatbox",
		position = 5
	)
	default boolean playerOption()
	{
		return true;
	}

	@ConfigItem(
		keyName = "hideDefaultLookup",
		name = "Hide default 'Lookup' menu",
		description = "Hide RuneLite's default Hiscores 'Lookup' option from right-click menus (players, friends, clan, CC, chatbox)",
		position = 6
	)
	default boolean hideDefaultLookup()
	{
		return false;
	}

	@ConfigItem(
		keyName = "autoLoadSelfOnLogin",
		name = "Auto-load own account on login",
		description = "Automatically load your own Smart Hiscores profile with live tracking on login",
		position = 7
	)
	default boolean autoLoadSelfOnLogin()
	{
		return true;
	}
}
