package com.allocprofiler;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordingStream;

/**
 * Streams JFR allocation events and attributes their bytes to whichever
 * plugin's code appears innermost in the allocating stack.
 *
 * Uses the per-TLAB events rather than jdk.ObjectAllocationSample. The latter
 * gives each sample every byte the thread allocated since the last sample, so
 * on a shared thread (the RuneLite client thread) one plugin making large
 * arrays absorbs other plugins' bytes. In testing that skewed a true 16:1 split
 * to around 4000:1; with the TLAB events it measured 11-14:1.
 *
 * Uses no RuneLite classes, so it can be tested on its own.
 */
public class AllocationSampler implements AutoCloseable
{
    public static final String UNATTRIBUTED = "(client / unattributed)";

    private static final String IN_NEW_TLAB = "jdk.ObjectAllocationInNewTLAB";
    private static final String OUTSIDE_TLAB = "jdk.ObjectAllocationOutsideTLAB";

    /** Package prefix ("a.b.c.") -> display name, longest prefixes first. */
    private final List<Map.Entry<String, String>> prefixes;
    /** Class name -> owner (plugin name or UNATTRIBUTED). Saves re-matching hot frames. */
    private final Map<String, String> classOwnerCache = new ConcurrentHashMap<>();
    /** Owner -> sampled bytes since start. */
    private final Map<String, LongAdder> totals = new ConcurrentHashMap<>();
    /** Owner -> number of events credited. Few events means a rough estimate. */
    private final Map<String, LongAdder> counts = new ConcurrentHashMap<>();

    private RecordingStream stream;

    /**
     * @param packageToName plugin package name -> display name
     */
    public AllocationSampler(Map<String, String> packageToName)
    {
        List<Map.Entry<String, String>> list = new ArrayList<>();
        packageToName.forEach((pkg, name) -> list.add(Map.entry(pkg + ".", name)));
        list.sort(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed());
        this.prefixes = list;
    }

    public static boolean isSupported()
    {
        return Runtime.version().feature() >= 14;
    }

    public synchronized void start()
    {
        if (stream != null)
        {
            return;
        }
        stream = new RecordingStream();
        stream.enable(IN_NEW_TLAB).withStackTrace();
        stream.enable(OUTSIDE_TLAB).withStackTrace();
        stream.setMaxAge(Duration.ofSeconds(10));
        // A new-TLAB event stands for the whole TLAB it opened; an
        // outside-TLAB event is one exact allocation.
        stream.onEvent(IN_NEW_TLAB, e -> record(e, e.getLong("tlabSize")));
        stream.onEvent(OUTSIDE_TLAB, e -> record(e, e.getLong("allocationSize")));
        stream.startAsync();
    }

    private void record(RecordedEvent event, long weight)
    {
        String owner = attribute(event.getStackTrace());
        totals.computeIfAbsent(owner, k -> new LongAdder()).add(weight);
        counts.computeIfAbsent(owner, k -> new LongAdder()).increment();
    }

    /** Walks from the innermost frame outward and returns the first plugin found. */
    String attribute(RecordedStackTrace trace)
    {
        if (trace == null)
        {
            return UNATTRIBUTED;
        }
        for (RecordedFrame frame : trace.getFrames())
        {
            if (frame.getMethod() == null)
            {
                continue;
            }
            RecordedClass type = frame.getMethod().getType();
            if (type == null)
            {
                continue;
            }
            String owner = ownerOf(type.getName());
            if (owner != null)
            {
                return owner;
            }
        }
        return UNATTRIBUTED;
    }

    /** Returns the plugin owning this class, or null if it belongs to no plugin. */
    String ownerOf(String className)
    {
        String cached = classOwnerCache.get(className);
        if (cached == null)
        {
            cached = UNATTRIBUTED;
            for (Map.Entry<String, String> p : prefixes)
            {
                if (className.startsWith(p.getKey()))
                {
                    cached = p.getValue();
                    break;
                }
            }
            classOwnerCache.put(className, cached);
        }
        return cached == UNATTRIBUTED ? null : cached;
    }

    /** Copy of cumulative sampled bytes per owner. */
    public Map<String, Long> snapshot()
    {
        Map<String, Long> out = new HashMap<>();
        totals.forEach((k, v) -> out.put(k, v.sum()));
        return out;
    }

    /** Copy of the number of events credited per owner. */
    public Map<String, Long> sampleCounts()
    {
        Map<String, Long> out = new HashMap<>();
        counts.forEach((k, v) -> out.put(k, v.sum()));
        return out;
    }

    public void reset()
    {
        totals.clear();
        counts.clear();
    }

    @Override
    public synchronized void close()
    {
        if (stream != null)
        {
            stream.close();
            stream = null;
        }
    }
}