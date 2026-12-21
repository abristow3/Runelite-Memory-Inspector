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

import com.google.inject.Inject;
import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@PluginDescriptor(
		name = "Leaky Test Plugin",
		description = "Deliberately leaks memory, to test the Memory Inspector",
		developerPlugin = true,
		enabledByDefault = false
)
public class LeakyTestPlugin extends Plugin
{
	static final int TICK_SECONDS = 10;
	// Each LeakedRecord, and each 100-character String with its byte array, is 144 bytes
	// (64-bit JVM with compressed pointers and compact strings, the defaults).
	static final int ITEM_BYTES = 144;
	private static final double TICKS_PER_HOUR = 3600.0 / TICK_SECONDS;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private LeakyTestConfig config;

	private List<LeakedRecord> records = new ArrayList<>();
	private List<String> strings = new ArrayList<>();
	private ScheduledFuture<?> task;
	private long counter;

	@Provides
	LeakyTestConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(LeakyTestConfig.class);
	}

	@Override
	protected void startUp()
	{
		task = executor.scheduleAtFixedRate(this::leak, TICK_SECONDS, TICK_SECONDS, TimeUnit.SECONDS);
	}

	@Override
	protected void shutDown()
	{
		task.cancel(false);
		release();
	}

	private static int itemsPerTick(int mbPerHour)
	{
		return (int) Math.round(mbPerHour * 1024.0 * 1024.0 / TICKS_PER_HOUR / ITEM_BYTES);
	}

	private synchronized void leak()
	{
		// Read each tick, so changes in the config take effect within 10 seconds.
		LeakType type = config.leakType();
		int count = itemsPerTick(config.mbPerHour());
		for (int i = 0; i < count; i++)
		{
			if (type.leaksRecords())
			{
				records.add(new LeakedRecord(counter));
			}
			if (type.leaksStrings())
			{
				strings.add(String.format("%0100d", counter));
			}
			counter++;
		}
	}

	private synchronized void release()
	{
		// new lists rather than clearing, which would keep the large backing arrays.
		records = new ArrayList<>();
		strings = new ArrayList<>();
	}
}
