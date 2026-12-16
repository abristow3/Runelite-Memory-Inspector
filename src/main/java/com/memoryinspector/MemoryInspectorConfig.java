/*
 * Copyright (c) 2026, Alex Bristow <https://github.com/abristow3>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.memoryinspector;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(MemoryInspectorConfig.GROUP)
public interface MemoryInspectorConfig extends Config
{
	String GROUP = "memoryinspector";

	@Range(min = 30, max = 300)
	@Units(Units.SECONDS)
	@ConfigItem(
			keyName = "snapshotIntervalSeconds",
			name = "Snapshot interval",
			description = "How often to count the memory each plugin holds",
			position = 1
	)
	default int snapshotIntervalSeconds()
	{
		return 30;
	}

	@Range(min = 10, max = 60)
	@Units(Units.MINUTES)
	@ConfigItem(
			keyName = "trendWindowMinutes",
			name = "Trend window",
			description = "How much recent history the growth figures are fitted over",
			position = 2
	)
	default int trendWindowMinutes()
	{
		return 15;
	}

	@ConfigItem(
		keyName = "autoHeapDump",
		name = "Auto heap dump",
		description = "Save a heap dump, once, when memory still in use after garbage collection passes the threshold.",
		position = 3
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
		position = 4
	)
	default int autoHeapDumpThreshold()
	{
		return 90;
	}

	@ConfigItem(
		keyName = "compressHeapDumps",
		name = "Compress heap dumps",
		description = "Write dumps about a third of the size. Compressing happens after the dump, so the freeze is no longer, but it needs extra disk space while it runs.",
		position = 5
	)
	default boolean compressHeapDumps()
	{
		return false;
	}
}
