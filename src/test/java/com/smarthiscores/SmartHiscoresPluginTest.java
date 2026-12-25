package com.smarthiscores;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class SmartHiscoresPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(SmartHiscoresPlugin.class);
		RuneLite.main(args);
	}
}
