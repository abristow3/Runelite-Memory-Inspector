package com.leakytest;

import com.google.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

/**
 * Deliberately leaks a known amount of memory, to check the Memory
 * Inspector's figures. Every 10 seconds it keeps:
 * <ul>
 * <li>2,000 {@link LeakedRecord}s of its own class: 288 KB, so about
 * <b>99 MB/hour</b> that the inspector should credit to this plugin;</li>
 * <li>1,000 strings of about 140 bytes: about <b>50 MB/hour</b> that it
 * can't credit, since strings count under Java's own classes. They should
 * still show in the live heap's growth.</li>
 * </ul>
 * Switching the plugin off releases everything. Off by default.
 */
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
