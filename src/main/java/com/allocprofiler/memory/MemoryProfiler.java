package com.allocprofiler.memory;

import com.allocprofiler.AllocationProfilerConfig;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.management.JMException;
import lombok.extern.slf4j.Slf4j;

/**
 * Runs held-memory tracking: class histograms on a timer, plus manual and
 * automatic heap dumps. Everything runs on one background thread of its own,
 * so a snapshot and a dump never overlap and neither blocks the UI or the
 * allocation tick. RuneLite's shared executor isn't used, since a long dump
 * would stall every plugin's tasks.
 */
@Slf4j
final class MemoryProfiler implements AutoCloseable
{
    private static final long FIRST_SNAPSHOT_SECONDS = 5;
    private static final long AUTO_DUMP_CHECK_SECONDS = 5;

    private final PackageOwners owners;
    private final HeapMonitor heapMonitor;
    private final AllocationProfilerConfig config;
    private final HeapDumper dumper;
    private final AutoDumpPolicy autoDump;
    private final Consumer<MemoryReport> listener;
    private final HeldMemoryTracker tracker = new HeldMemoryTracker();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r ->
    {
        Thread t = new Thread(r, "alloc-profiler-memory");
        t.setDaemon(true);
        return t;
    });
    private long nextSnapshotAtMillis;
    private String dumpStatus = "";

    MemoryProfiler(PackageOwners owners, HeapMonitor heapMonitor, AllocationProfilerConfig config,
                   HeapDumper dumper, AutoDumpPolicy autoDump, Consumer<MemoryReport> listener)
    {
        this.owners = owners;
        this.heapMonitor = heapMonitor;
        this.config = config;
        this.dumper = dumper;
        this.autoDump = autoDump;
        this.listener = listener;
    }

    void start()
    {
        scheduleSnapshot(FIRST_SNAPSHOT_SECONDS);
        executor.scheduleWithFixedDelay(this::checkAutoDump, AUTO_DUMP_CHECK_SECONDS, AUTO_DUMP_CHECK_SECONDS,
                TimeUnit.SECONDS);
        executor.execute(this::publish);
    }

    /** Takes a heap dump on the memory thread and reports the outcome to {@code done}. */
    void dumpNow(Consumer<String> done)
    {
        executor.execute(() ->
        {
            dump(false);
            publish();
            done.accept(dumpStatus);
        });
    }

    void reset()
    {
        executor.execute(() ->
        {
            tracker.clear();
            publish();
        });
    }

    @Override
    public void close()
    {
        executor.shutdownNow();
    }

    private void scheduleSnapshot(long delaySeconds)
    {
        nextSnapshotAtMillis = System.currentTimeMillis() + delaySeconds * 1000;
        executor.schedule(this::snapshot, delaySeconds, TimeUnit.SECONDS);
    }

    private void snapshot()
    {
        try
        {
            long start = System.nanoTime();
            List<ClassUsage> histogram = ClassHistogram.take();
            long pauseMillis = (System.nanoTime() - start) / 1_000_000;
            tracker.add(HeldSnapshot.of(histogram, owners, System.currentTimeMillis(), HeapMonitor.usedNow(),
                    pauseMillis));
        }
        catch (JMException | RuntimeException ex)
        {
            log.warn("Memory snapshot failed", ex);
        }
        finally
        {
            // Re-read each time, so a changed interval applies from the next snapshot.
            scheduleSnapshot(TimeUnit.MINUTES.toSeconds(config.snapshotInterval()));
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
                    tracker.liveHeapGrowth(), heapMonitor.snapshot(), nextSnapshotAtMillis, dumpStatus));
        }
        catch (RuntimeException ex)
        {
            log.warn("Memory report failed", ex);
        }
    }
}