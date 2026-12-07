package com.allocprofiler.memory;


import java.util.Locale;
import java.util.StringJoiner;

/**
 * The block of text at the top of the panel: short lines that fit the
 * 225px sidebar.
 */
final class SummaryFormatter
{
    private SummaryFormatter()
    {
    }

    static String format(AllocationReport s)
    {
        HeapStats heap = s.getHeap();
        GcPauseStats gc = heap.getPauses();
        StringJoiner lines = new StringJoiner("\n");
        lines.add("Session " + duration(s.getSessionSeconds()));
        lines.add(f("Allocated %,.0f MB · %.1f MB/s", s.allocatedMb(), s.sessionMbPerSecond()));
        lines.add(f("Rate now %.1f · 20s avg %.1f MB/s", s.nowMbPerSecond(), s.avgMbPerSecond()));
        lines.add(f("Heap %,d / %,d MB (%.0f%%)",
                ByteUnits.toWholeMb(heap.getUsedBytes()), ByteUnits.toWholeMb(heap.limitBytes()), heap.usedPercent()));
        lines.add(heap.getAfterGc().map(SummaryFormatter::afterGcLine).orElse("After GC: none yet"));
        lines.add(f("GC pauses %,d · %,d ms · max %,d ms", gc.getCount(), gc.getTotalMs(), gc.getLongestMs()));
        lines.add(f("GC time %.1f%% of last minute", gc.getRecentPercent()));
        return lines.toString();
    }

    /** "4m 07s", or "2h 15m" from an hour on. */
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
                ByteUnits.toWholeMb(a.getLastBytes()), ByteUnits.toWholeMb(a.getLowBytes()), ByteUnits.toWholeMb(a.getHighBytes()));
    }

    private static String f(String format, Object... args)
    {
        return String.format(Locale.ROOT, format, args);
    }
}