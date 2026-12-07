package com.allocprofiler;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(AllocationProfilerConfig.GROUP)
public interface AllocationProfilerConfig extends Config
{
	String GROUP = "allocationprofiler";

	@Range(min = 1, max = 60)
	@Units(Units.MINUTES)
	@ConfigItem(
		keyName = "snapshotInterval",
		name = "Memory snapshot interval",
		description = "How often to count the memory each plugin holds. Each count pauses the client briefly.",
		position = 1
	)
	default int snapshotInterval()
	{
		return 10;
	}

	@ConfigItem(
		keyName = "autoHeapDump",
		name = "Auto heap dump",
		description = "Save a heap dump, once, when memory still in use after garbage collection passes the threshold.",
		position = 2
	)
	default boolean autoHeapDump()
	{
		return true;
	}

	@Range(min = 50, max = 99)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "autoHeapDumpThreshold",
		name = "Auto dump threshold",
		description = "Share of the maximum heap that triggers the automatic dump.",
		position = 3
	)
	default int autoHeapDumpThreshold()
	{
		return 90;
	}

	@ConfigItem(
		keyName = "compressHeapDumps",
		name = "Compress heap dumps",
		description = "Write dumps about a third of the size. Compressing happens after the dump, so the freeze is no longer, but it needs extra disk space while it runs.",
		position = 4
	)
	default boolean compressHeapDumps()
	{
		return false;
	}
}
