package com.allocprofiler.report;

import static com.allocprofiler.util.ByteUnits.toWholeMb;

import com.allocprofiler.heap.GcPauseStats;
import com.allocprofiler.heap.HeapAfterGc;
import com.allocprofiler.heap.HeapStats;
import java.util.Locale;
import java.util.StringJoiner;

public final class SummaryFormatter
{
    private SummaryFormatter()
    {
    }

    public static String format(ProfilerSnapshot s)
    {
        HeapStats heap = s.heap();
        GcPauseStats gc = heap.pauses();
        StringJoiner lines = new StringJoiner("\n");
        lines.add("Session " + duration(s.sessionSeconds()));
        lines.add(f("Allocated %,.0f MB · %.1f MB/s", s.allocatedMb(), s.sessionMbPerSecond()));
        lines.add(f("Rate now %.1f · 10s avg %.1f MB/s", s.nowMbPerSecond(), s.avgMbPerSecond()));
        lines.add(f("Heap %,d / %,d MB (%.0f%%)",
                toWholeMb(heap.usedBytes()), toWholeMb(heap.limitBytes()), heap.usedPercent()));
        lines.add(heap.afterGc().map(SummaryFormatter::afterGcLine).orElse("After GC: none yet"));
        lines.add(f("GC pauses %,d · %,d ms · max %,d ms", gc.count(), gc.totalMs(), gc.longestMs()));
        lines.add(f("GC time %.1f%% of last minute", gc.recentPercent()));
        return lines.toString();
    }

    static String duration(double seconds)
    {
        long s = (long) seconds;
        return s >= 3600
                ? f("%dh %02dm", s / 3600, (s % 3600) / 60)
                : f("%dm %02ds", s / 60, s % 60);
    }

    private static String afterGcLine(HeapAfterGc a)
    {
        return f("After GC %,d MB (low %,d · high %,d)",
                toWholeMb(a.lastBytes()), toWholeMb(a.lowBytes()), toWholeMb(a.highBytes()));
    }

    private static String f(String format, Object... args)
    {
        return String.format(Locale.ROOT, format, args);
    }
}
