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

package com.leakytest;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup("leakytest")
public interface LeakyTestConfig extends Config
{
	@ConfigItem(
			keyName = "leakRecords",
			name = "Leak records",
			description = "Records are the plugin's own class, so the inspector can name it.",
			position = 1
	)
	default boolean leakRecords()
	{
		return true;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "recordsMbPerHour",
			name = "Records rate (MB/hour)",
			description = "How fast records leak.",
			position = 2
	)
	default int recordsMbPerHour()
	{
		return 100;
	}

	@ConfigItem(
			keyName = "leakStrings",
			name = "Leak Strings",
			description = "Strings are Java's own class, so they show up as unattributed growth.",
			position = 3
	)
	default boolean leakStrings()
	{
		return true;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "stringsMbPerHour",
			name = "Strings rate (MB/hour)",
			description = "How fast Strings leak.",
			position = 4
	)
	default int stringsMbPerHour()
	{
		return 100;
	}

	@ConfigItem(
			keyName = "leakMap",
			name = "Leak map cache",
			description = "A HashMap of Integer to String that never evicts, the most common real plugin leak.",
			position = 5
	)
	default boolean leakMap()
	{
		return false;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "mapMbPerHour",
			name = "Map cache rate (MB/hour)",
			description = "How fast the map cache grows.",
			position = 6
	)
	default int mapMbPerHour()
	{
		return 100;
	}

	@ConfigItem(
			keyName = "leakImages",
			name = "Leak images",
			description = "64x64 BufferedImages, each holding a large int[] of pixels.",
			position = 7
	)
	default boolean leakImages()
	{
		return false;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "imagesMbPerHour",
			name = "Images rate (MB/hour)",
			description = "How fast images leak.",
			position = 8
	)
	default int imagesMbPerHour()
	{
		return 100;
	}

	@ConfigItem(
			keyName = "leakNpcs",
			name = "Leak NPCs it sees",
			description = "Keeps every spawned NPC and never lets go on despawn. Created by the client, held by this plugin.",
			position = 9
	)
	default boolean leakNpcs()
	{
		return false;
	}

	@ConfigItem(
			keyName = "leakRuneLiteObjects",
			name = "Leak RuneLite objects",
			description = "Creates RuneLite objects through the client and keeps them. Created and held by this plugin.",
			position = 10
	)
	default boolean leakRuneLiteObjects()
	{
		return false;
	}

	@Range(min = 1, max = 10000)
	@ConfigItem(
			keyName = "runeLiteObjectsPerTick",
			name = "RuneLite objects per 10 s",
			description = "How many RuneLite objects to create every 10 seconds.",
			position = 11
	)
	default int runeLiteObjectsPerTick()
	{
		return 200;
	}

	@ConfigItem(
			keyName = "leakListeners",
			name = "Leak event listeners",
			description = "Registers listeners on the event bus and never unregisters them. Created by this plugin, held by the event bus.",
			position = 12
	)
	default boolean leakListeners()
	{
		return false;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "listenersPerTick",
			name = "Listeners per 10 s",
			description = "How many listeners to register every 10 seconds.",
			position = 13
	)
	default int listenersPerTick()
	{
		return 50;
	}

	@Range(max = 600)
	@Units(Units.MINUTES)
	@ConfigItem(
			keyName = "startAfterMinutes",
			name = "Start after",
			description = "Minutes after the plugin is turned on before leaking starts. 0 starts immediately",
			position = 14
	)
	default int startAfterMinutes()
	{
		return 0;
	}

	@Range(max = 600)
	@Units(Units.MINUTES)
	@ConfigItem(
			keyName = "stopAfterMinutes",
			name = "Stop after",
			description = "Minutes after the plugin is turned on to stop leaking and free the memory. 0 never stops",
			position = 15
	)
	default int stopAfterMinutes()
	{
		return 15;
	}
}