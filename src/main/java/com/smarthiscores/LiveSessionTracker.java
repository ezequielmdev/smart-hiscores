package com.smarthiscores;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.runelite.client.util.Text;

/**
 * Tracks live local player kill counts and skill changes from game events
 * so the player's own Smart Hiscores panel updates immediately without relogging.
 */
public class LiveSessionTracker
{
	// Matches standard OSRS kill count messages, e.g.:
	// "Your Vorkath kill count is: 412."
	// "Your completed Chambers of Xeric count is: 154."
	// "Your completed Theatre of Blood: Hard Mode count is: 25."
	// "Your completed Tombs of Amascut: Expert Mode count is: 88."
	// "Your Barrows chest count is: 120."
	private static final Pattern KILL_COUNT_PATTERN = Pattern.compile(
		"Your (?:completed )?(.+?) (?:kill |chest |completion )?count is:? ([\\d,]+)\\.?",
		Pattern.CASE_INSENSITIVE
	);

	private final Map<String, Long> liveBossKc = new ConcurrentHashMap<>();
	private final Map<String, Long> sessionBossDeltas = new ConcurrentHashMap<>();
	private final Map<String, Integer> liveSkillLevels = new ConcurrentHashMap<>();
	private final Map<String, Integer> liveSkillXp = new ConcurrentHashMap<>();

	public boolean onChatMessage(String rawMessage)
	{
		if (rawMessage == null || rawMessage.isEmpty())
		{
			return false;
		}
		String clean = Text.removeTags(rawMessage).trim();
		Matcher matcher = KILL_COUNT_PATTERN.matcher(clean);
		if (!matcher.find())
		{
			return false;
		}

		String bossRaw = matcher.group(1).trim();
		String countStr = matcher.group(2).replace(",", "");
		long count;
		try
		{
			count = Long.parseLong(countStr);
		}
		catch (NumberFormatException ex)
		{
			return false;
		}

		String key = normalize(bossRaw);
		liveBossKc.put(key, count);
		sessionBossDeltas.merge(key, 1L, Long::sum);
		return true;
	}

	public void onStatChanged(String skillName, int realLevel, int xp)
	{
		String key = normalize(skillName);
		liveSkillLevels.put(key, realLevel);
		liveSkillXp.put(key, xp);
	}

	public Map<String, Long> getLiveBossKc()
	{
		return Collections.unmodifiableMap(liveBossKc);
	}

	public Map<String, Long> getSessionBossDeltas()
	{
		return Collections.unmodifiableMap(sessionBossDeltas);
	}

	public Integer getLiveSkillLevel(String skillName)
	{
		return liveSkillLevels.get(normalize(skillName));
	}

	public Integer getLiveSkillXp(String skillName)
	{
		return liveSkillXp.get(normalize(skillName));
	}

	public long getTotalSessionKills()
	{
		long sum = 0;
		for (Long v : sessionBossDeltas.values())
		{
			sum += v;
		}
		return sum;
	}

	public void reset()
	{
		liveBossKc.clear();
		sessionBossDeltas.clear();
		liveSkillLevels.clear();
		liveSkillXp.clear();
	}

	public static String normalize(String name)
	{
		if (name == null)
		{
			return "";
		}
		return name.toLowerCase(Locale.ROOT)
			.replace("'", "")
			.replace("’", "")
			.trim();
	}
}
