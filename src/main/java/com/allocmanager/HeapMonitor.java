package com.allocprofiler;

import com.sun.management.GarbageCollectionNotificationInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.management.ListenerNotFoundException;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

/**
 * Whole-client heap and garbage collection figures, from the JVM's own
 * monitoring beans. Listens for GC notifications, so nothing is polled.
 *
 * Uses no RuneLite classes, so it can be tested on its own.
 */
public class HeapMonitor implements AutoCloseable
{
    public record Stats(
            long heapUsed, long heapCommitted, long heapMax,
            long afterGcLast, long afterGcLow, long afterGcHigh,
            long pauses, long pauseMsTotal, long pauseMsMax,
            double pausePctRecent, String collectors)
    {
    }

    private static final long RECENT_MS = 60_000;

    private final Set<String> heapPools = new HashSet<>();
    private final String collectors;
    private final List<Runnable> unregister = new ArrayList<>();

    /** {end time ms, duration ms} of pauses in the last RECENT_MS. */
    private final Deque<long[]> recentPauses = new ArrayDeque<>();
    private long startMs = System.currentTimeMillis();
    private long pauses;
    private long pauseMsTotal;
    private long pauseMsMax;
    private long afterGcLast = -1;
    private long afterGcLow = -1;
    private long afterGcHigh = -1;

    public HeapMonitor()
    {
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans())
        {
            if (pool.getType() == MemoryType.HEAP)
            {
                heapPools.add(pool.getName());
            }
        }
        List<String> names = new ArrayList<>();
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans())
        {
            names.add(gc.getName());
        }
        collectors = String.join(" + ", names);
    }

    public synchronized void start()
    {
        if (!unregister.isEmpty())
        {
            return;
        }
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans())
        {
            if (!(gc instanceof NotificationEmitter emitter))
            {
                continue;
            }
            NotificationListener listener = (notification, handback) ->
            {
                if (GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType()))
                {
                    onGc(GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData()));
                }
            };
            emitter.addNotificationListener(listener, null, null);
            unregister.add(() ->
            {
                try
                {
                    emitter.removeNotificationListener(listener);
                }
                catch (ListenerNotFoundException ignored)
                {
                }
            });
        }
    }

    /**
     * Concurrent cycles (G1 Concurrent GC, ZGC Cycles) run alongside the game.
     * Only stop-the-world pauses freeze the client.
     */
    static boolean isPause(String gcName, String gcAction)
    {
        String s = (gcName + " " + gcAction).toLowerCase(Locale.ROOT);
        return !s.contains("concurrent") && !s.contains("cycles");
    }

    private synchronized void onGc(GarbageCollectionNotificationInfo info)
    {
        if (!isPause(info.getGcName(), info.getGcAction()))
        {
            return;
        }
        long duration = info.getGcInfo().getDuration();
        pauses++;
        pauseMsTotal += duration;
        pauseMsMax = Math.max(pauseMsMax, duration);

        long now = System.currentTimeMillis();
        recentPauses.addLast(new long[]{now, duration});
        prune(now);

        long after = 0;
        for (Map.Entry<String, MemoryUsage> e : info.getGcInfo().getMemoryUsageAfterGc().entrySet())
        {
            if (heapPools.contains(e.getKey()))
            {
                after += e.getValue().getUsed();
            }
        }
        afterGcLast = after;
        afterGcLow = afterGcLow < 0 ? after : Math.min(afterGcLow, after);
        afterGcHigh = Math.max(afterGcHigh, after);
    }

    private void prune(long now)
    {
        while (!recentPauses.isEmpty() && recentPauses.peekFirst()[0] < now - RECENT_MS)
        {
            recentPauses.removeFirst();
        }
    }

    public synchronized Stats snapshot()
    {
        long now = System.currentTimeMillis();
        prune(now);
        long recentMs = 0;
        for (long[] p : recentPauses)
        {
            recentMs += p[1];
        }
        // Before a full minute has passed, measure against the time so far.
        long window = Math.max(1, Math.min(RECENT_MS, now - startMs));

        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        return new Stats(heap.getUsed(), heap.getCommitted(), heap.getMax(),
                afterGcLast, afterGcLow, afterGcHigh,
                pauses, pauseMsTotal, pauseMsMax,
                100.0 * recentMs / window, collectors);
    }

    public synchronized void reset()
    {
        startMs = System.currentTimeMillis();
        recentPauses.clear();
        pauses = 0;
        pauseMsTotal = 0;
        pauseMsMax = 0;
        afterGcLast = -1;
        afterGcLow = -1;
        afterGcHigh = -1;
    }

    @Override
    public synchronized void close()
    {
        unregister.forEach(Runnable::run);
        unregister.clear();
    }
}