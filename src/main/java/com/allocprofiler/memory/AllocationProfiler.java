package com.allocprofiler.memory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * Runs allocation tracking: owns the sampler, calibrator and rate tracker,
 * and once per tick hands an {@link AllocationReport} to a listener, on its
 * own thread.
 */
@Slf4j
final class AllocationProfiler implements AutoCloseable
{

	private final PluginCatalog catalog;
	private final HeapMonitor heapMonitor;
	private final Consumer<AllocationReport> listener;
	private final AllocationSampler sampler;
	private final AllocationCalibrator calibrator = new AllocationCalibrator(ThreadAllocationCounter.fromJvm());
	private final RateTracker rates = new RateTracker(System.nanoTime());
	private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(r ->
	{
		Thread t = new Thread(r, "alloc-profiler-tick");
		t.setDaemon(true);
		return t;
	});

	AllocationProfiler(PluginCatalog catalog, HeapMonitor heapMonitor, Consumer<AllocationReport> listener)
	{
		this.catalog = catalog;
		this.heapMonitor = heapMonitor;
		this.listener = listener;
		this.sampler = new AllocationSampler(catalog.owners());
	}

	void start() throws IOException
	{
		sampler.start();
		reset();
		ticker.scheduleAtFixedRate(this::tick, RateTracker.TICK_SECONDS, RateTracker.TICK_SECONDS, TimeUnit.SECONDS);
	}

	/** Clears every counter and starts a new session. Safe to call from any thread. */
	synchronized void reset()
	{
		sampler.reset();
		calibrator.reset();
		rates.reset(System.nanoTime());
	}

	@Override
	public void close()
	{
		ticker.shutdownNow();
		sampler.close();
	}

	private void tick()
	{
		try
		{
			sampler.collect();
			listener.accept(capture());
		}
		catch (RuntimeException ex)
		{
			// An exception escaping would cancel all future ticks.
			log.warn("Allocation profiler tick failed", ex);
		}
	}

	private synchronized AllocationReport capture()
	{
		long now = System.nanoTime();
		Map<String, AllocationTotals> totals = calibrator.update(sampler.totalsByThread());
		List<PluginRates> shown = rates.update(totals, now).stream()
			.filter(row -> catalog.isShown(row.getName()))
			.collect(Collectors.toList());
		long allocated = totals.values().stream().mapToLong(AllocationTotals::getBytes).sum();
		return new AllocationReport(shown, rates.sessionSeconds(now), allocated,
			calibrator.isExact(), heapMonitor.snapshot(), catalog.enabledPluginCount());
	}
}
