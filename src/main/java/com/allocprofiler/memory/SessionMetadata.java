package com.allocprofiler.memory;


import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToLongFunction;
import net.runelite.client.RuneLiteProperties;

/**
 * Key/value details describing the machine and session, written at the top
 * of an exported CSV so a file makes sense on its own.
 */
final class SessionMetadata
{
	private SessionMetadata()
	{
	}

	/** Insertion-ordered, so the file lists them in a sensible order. */
	static Map<String, String> describe(AllocationReport s, LocalDateTime capturedAt)
	{
		HeapStats heap = s.getHeap();
		Map<String, String> m = new LinkedHashMap<>();
		m.put("captured_at", capturedAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
		m.put("runelite_version", RuneLiteProperties.getVersion());
		m.put("java_version", System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
		m.put("os", System.getProperty("os.name") + " " + System.getProperty("os.version")
				+ " " + System.getProperty("os.arch"));
		m.put("cpu_cores", String.valueOf(Runtime.getRuntime().availableProcessors()));
		m.put("garbage_collector", heap.getCollectors());
		m.put("byte_totals", s.isExactTotals() ? "exact per thread, split by samples" : "sampled estimate");
		m.put("tlab_size_bytes", JvmSettings.option("TLABSize"));
		m.put("tlab_resize", JvmSettings.option("ResizeTLAB"));
		m.put("plugins_enabled", String.valueOf(s.getEnabledPlugins()));
		m.put("session_seconds", f("%.0f", s.getSessionSeconds()));
		m.put("allocated_total_mb", f("%.1f", s.allocatedMb()));
		m.put("allocated_avg_mb_per_s", f("%.2f", s.sessionMbPerSecond()));
		m.put("heap_used_mb", String.valueOf(ByteUnits.toWholeMb(heap.getUsedBytes())));
		m.put("heap_committed_mb", String.valueOf(ByteUnits.toWholeMb(heap.getCommittedBytes())));
		m.put("heap_max_mb", String.valueOf(ByteUnits.toWholeMb(heap.getMaxBytes())));
		m.put("heap_after_gc_last_mb", afterGcMb(heap.getAfterGc(), HeapAfterGc::getLastBytes));
		m.put("heap_after_gc_low_mb", afterGcMb(heap.getAfterGc(), HeapAfterGc::getLowBytes));
		m.put("heap_after_gc_high_mb", afterGcMb(heap.getAfterGc(), HeapAfterGc::getHighBytes));
		m.put("gc_pauses", String.valueOf(heap.getPauses().getCount()));
		m.put("gc_pause_total_ms", String.valueOf(heap.getPauses().getTotalMs()));
		m.put("gc_pause_longest_ms", String.valueOf(heap.getPauses().getLongestMs()));
		m.put("gc_pause_pct_last_minute", f("%.2f", heap.getPauses().getRecentPercent()));
		return m;
	}

	/** Blank until the first collection. */
	private static String afterGcMb(Optional<HeapAfterGc> afterGc, ToLongFunction<HeapAfterGc> field)
	{
		return afterGc.map(a -> String.valueOf(ByteUnits.toWholeMb(field.applyAsLong(a)))).orElse("");
	}

	private static String f(String format, Object... args)
	{
		return String.format(Locale.ROOT, format, args);
	}
}
