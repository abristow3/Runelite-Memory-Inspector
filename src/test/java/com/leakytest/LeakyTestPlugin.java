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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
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
	static final int RECORDS_PER_TICK = 2_000;
	static final int STRINGS_PER_TICK = 1_000;
	static final int TICK_SECONDS = 10;
	private static final String PADDING = "x".repeat(100);

	@Inject
	private ScheduledExecutorService executor;

	private final List<LeakedRecord> records = new ArrayList<>();
	private final List<String> strings = new ArrayList<>();
	private ScheduledFuture<?> task;
	private long counter;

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

	private synchronized void leak()
	{
		for (int r = 0; r < RECORDS_PER_TICK; r++)
		{
			records.add(new LeakedRecord(counter++));
		}
		for (int s = 0; s < STRINGS_PER_TICK; s++)
		{
			strings.add(PADDING + counter++);
		}
	}

	private synchronized void release()
	{
		records.clear();
		strings.clear();
	}
}
