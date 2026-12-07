package com.allocprofiler;

import com.leakytest.LeakyTestPlugin;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

public class AllocationProfilerPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(AllocationProfilerPlugin.class, LeakyTestPlugin.class);
		RuneLite.main(args);
	}
}
