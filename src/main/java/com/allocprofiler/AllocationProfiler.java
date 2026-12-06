package com.allocprofiler;

import com.allocprofiler.heap.HeapMonitor;
import com.allocprofiler.rates.PluginRates;
import com.allocprofiler.rates.RateTracker;
import com.allocprofiler.report.ProfilerSnapshot;
import com.allocprofiler.sampling.AllocationSampler;
import com.allocprofiler.sampling.AllocationTotals;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class AllocationProfiler implements AutoCloseable
{
    private static final Logger log = LoggerFactory.getLogger(AllocationProfiler.class);

    private final PluginCatalog catalog;
    private final Consumer<ProfilerSnapshot> listener;
    private final AllocationSampler sampler;
    private final HeapMonitor heapMonitor = new HeapMonitor();
    private final RateTracker rates = new RateTracker(System.nanoTime());
    private final ScheduledExecutorService ticker = Executors.newSingleThreadScheduledExecutor(r ->
    {
        Thread t = new Thread(r, "alloc-profiler-tick");
        t.setDaemon(true);
        return t;
    });

    AllocationProfiler(PluginCatalog catalog, Consumer<ProfilerSnapshot> listener)
    {
        this.catalog = catalog;
        this.listener = listener;
        this.sampler = new AllocationSampler(catalog.rowNameByPackage());
    }

    void start()
    {
        sampler.start();
        heapMonitor.start();
        reset();
        ticker.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);
    }

    synchronized void reset()
    {
        sampler.reset();
        heapMonitor.reset();
        rates.reset(System.nanoTime());
    }

    @Override
    public void close()
    {
        ticker.shutdownNow();
        sampler.close();
        heapMonitor.close();
    }

    private void tick()
    {
        try
        {
            listener.accept(capture());
        }
        catch (RuntimeException ex)
        {
            log.warn("Allocation profiler tick failed", ex);
        }
    }

    private synchronized ProfilerSnapshot capture()
    {
        long now = System.nanoTime();
        Map<String, AllocationTotals> totals = sampler.totals();
        List<PluginRates> shown = rates.update(totals, now).stream()
                .filter(row -> catalog.isShown(row.name()))
                .toList();
        long allocated = totals.values().stream().mapToLong(AllocationTotals::bytes).sum();
        return new ProfilerSnapshot(shown, rates.sessionSeconds(now), allocated,
                heapMonitor.snapshot(), catalog.enabledPluginCount());
    }
}
