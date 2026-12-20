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
package com.memoryinspector.memory.tracking;

import com.memoryinspector.MemoryInspectorConfig;
import com.memoryinspector.memory.heap.AutoDumpPolicy;
import com.memoryinspector.memory.heap.ClassHistogram;
import com.memoryinspector.memory.heap.HeapDump;
import com.memoryinspector.memory.heap.HeapDumper;
import com.memoryinspector.memory.model.ClassUsage;
import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.common.jvm.HeapMonitor;
import com.memoryinspector.common.plugins.PackageOwners;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.management.JMException;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;

@Slf4j
public final class MemoryProfiler implements AutoCloseable
{
	private static final long FIRST_SNAPSHOT_SECONDS = 5;
	private static final long AUTO_DUMP_CHECK_SECONDS = 5;

	private final PackageOwners owners;
	private final HeapMonitor heapMonitor;
	private final MemoryInspectorConfig config;
	private final HeapDumper dumper;
	private final AutoDumpPolicy autoDump;
	private final Consumer<MemoryReport> listener;
	private final HeldMemoryTracker tracker;
	private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r ->
	{
		Thread t = new Thread(r, "alloc-profiler-memory");
		t.setDaemon(true);
		return t;
	});
	private final Client client;

	private ScheduledFuture<?> nextSnapshot;
	private long nextSnapshotAtMillis;
	private String dumpStatus = "";
	private int droppedFrames;

	public MemoryProfiler(PackageOwners owners, HeapMonitor heapMonitor, MemoryInspectorConfig config,
		HeapDumper dumper, AutoDumpPolicy autoDump, Client client, Consumer<MemoryReport> listener)
	{
		this.owners = owners;
		this.heapMonitor = heapMonitor;
		this.config = config;
		this.dumper = dumper;
		this.autoDump = autoDump;
		this.listener = listener;
		this.tracker = new HeldMemoryTracker(config::trendWindowMinutes);
		this.client = client;
	}

	public void start()
	{
		scheduleSnapshot(FIRST_SNAPSHOT_SECONDS);
		executor.scheduleWithFixedDelay(this::checkAutoDump, AUTO_DUMP_CHECK_SECONDS, AUTO_DUMP_CHECK_SECONDS,
			TimeUnit.SECONDS);
		executor.execute(this::publish);
	}

	public void dumpNow(Consumer<String> done)
	{
		executor.execute(() ->
		{
			dump(false);
			publish();
			done.accept(dumpStatus);
		});
	}

	public void reset()
	{
		executor.execute(() ->
		{
			nextSnapshot.cancel(false);
			tracker.clear();
			scheduleSnapshot(FIRST_SNAPSHOT_SECONDS);
			publish();
		});
	}

	@Override
	public void close()
	{
		executor.shutdownNow();
	}

	public void refresh()
	{
		executor.execute(this::publish);
	}

	private void scheduleSnapshot(long delaySeconds)
	{
		nextSnapshotAtMillis = System.currentTimeMillis() + delaySeconds * 1000;
		nextSnapshot = executor.schedule(this::snapshot, delaySeconds, TimeUnit.SECONDS);
	}

	private void snapshot()
	{
		try
		{
			int fps = client.getFPS();
			long start = System.nanoTime();
			List<ClassUsage> histogram = ClassHistogram.take();
			long pauseMillis = (System.nanoTime() - start) / 1_000_000;
			droppedFrames = Math.round(pauseMillis * fps / 1000f);
			tracker.add(HeldSnapshot.of(histogram, owners, System.currentTimeMillis(), ClassHistogram.totalBytes(histogram),
				pauseMillis));
		}
		catch (JMException | RuntimeException ex)
		{
			log.warn("Memory snapshot failed", ex);
		}
		finally
		{
			// Re-read each time, so a changed interval applies from the next snapshot.
			scheduleSnapshot(config.snapshotIntervalSeconds());
			publish();
		}
	}

	private void checkAutoDump()
	{
		if (autoDump.shouldDump(config.autoHeapDump(), config.autoHeapDumpThreshold(), heapMonitor.snapshot()))
		{
			autoDump.markFired();
			dump(true);
			publish();
		}
	}

	private void dump(boolean automatic)
	{
		try
		{
			HeapDump dump = dumper.dump(config.compressHeapDumps(), automatic);
			dumpStatus = String.format(Locale.ROOT, "%s heap dump saved: %s (%,d MB, client paused %.1f s)",
				automatic ? "Automatic" : "Manual", dump.getFile(), dump.getBytes() >> 20, dump.getPauseMillis() / 1000.0);
			log.info("{}", dumpStatus);
		}
		catch (IOException ex)
		{
			dumpStatus = (automatic ? "Automatic" : "Manual") + " heap dump skipped: " + ex.getMessage();
			log.warn("{}", dumpStatus);
		}
	}

	private void publish()
	{
		try
		{
			listener.accept(new MemoryReport(tracker.ranked(), tracker.size(), tracker.latest().orElse(null),
					tracker.liveHeapGrowth(), heapMonitor.snapshot(), nextSnapshotAtMillis, dumpStatus,
					config.snapshotIntervalSeconds(), config.trendWindowMinutes(), droppedFrames));
		}
		catch (RuntimeException ex)
		{
			log.warn("Memory report failed", ex);
		}
	}
}
