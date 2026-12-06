package com.allocprofiler;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class AllocationProfilerPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(com.allocprofiler.AllocationProfilerPlugin.class);
		RuneLite.main(args);
	}
}