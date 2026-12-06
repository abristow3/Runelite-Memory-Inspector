package com.allocprofiler.report;

import static com.allocprofiler.util.ByteUnits.toWholeMb;

import com.allocprofiler.heap.HeapAfterGc;
import com.allocprofiler.heap.HeapStats;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToLongFunction;
import net.runelite.client.RuneLiteProperties;

public final class SessionMetadata
{
    private SessionMetadata()
    {
    }

    public static Map<String, String> describe(ProfilerSnapshot s, LocalDateTime capturedAt)
    {
        HeapStats heap = s.heap();
        Map<String, String> m = new LinkedHashMap<>();
        m.put("captured_at", capturedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        m.put("runelite_version", RuneLiteProperties.getVersion());
        m.put("java_version", System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        m.put("os", System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " " + System.getProperty("os.arch"));
        m.put("cpu_cores", String.valueOf(Runtime.getRuntime().availableProcessors()));
        m.put("garbage_collector", heap.collectors());
        m.put("plugins_enabled", String.valueOf(s.enabledPlugins()));
        m.put("session_seconds", f("%.0f", s.sessionSeconds()));
        m.put("allocated_total_mb", f("%.1f", s.allocatedMb()));
        m.put("allocated_avg_mb_per_s", f("%.2f", s.sessionMbPerSecond()));
        m.put("heap_used_mb", String.valueOf(toWholeMb(heap.usedBytes())));
        m.put("heap_committed_mb", String.valueOf(toWholeMb(heap.committedBytes())));
        m.put("heap_max_mb", String.valueOf(toWholeMb(heap.maxBytes())));
        m.put("heap_after_gc_last_mb", afterGcMb(heap.afterGc(), HeapAfterGc::lastBytes));
        m.put("heap_after_gc_low_mb", afterGcMb(heap.afterGc(), HeapAfterGc::lowBytes));
        m.put("heap_after_gc_high_mb", afterGcMb(heap.afterGc(), HeapAfterGc::highBytes));
        m.put("gc_pauses", String.valueOf(heap.pauses().count()));
        m.put("gc_pause_total_ms", String.valueOf(heap.pauses().totalMs()));
        m.put("gc_pause_longest_ms", String.valueOf(heap.pauses().longestMs()));
        m.put("gc_pause_pct_last_minute", f("%.2f", heap.pauses().recentPercent()));
        return m;
    }

    private static String afterGcMb(Optional<HeapAfterGc> afterGc, ToLongFunction<HeapAfterGc> field)
    {
        return afterGc.map(a -> String.valueOf(toWholeMb(field.applyAsLong(a)))).orElse("");
    }

    private static String f(String format, Object... args)
    {
        return String.format(Locale.ROOT, format, args);
    }
}
