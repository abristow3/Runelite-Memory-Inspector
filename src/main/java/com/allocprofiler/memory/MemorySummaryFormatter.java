package com.allocprofiler.memory;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * The lines at the top of the Memory tab: is the client heading for an
 * out-of-memory crash, and how fresh are the figures.
 */
final class MemorySummaryFormatter
{
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    private MemorySummaryFormatter()
    {
    }

    static String format(MemoryReport r)
    {
        StringJoiner lines = new StringJoiner("\n");
        lines.add(heapLine(r));
        if (r.getLatest() != null)
        {
            lines.add(pluginsLine(r.getLatest()));
        }
        lines.add(snapshotLine(r));
        if (!r.getDumpStatus().isEmpty())
        {
            lines.add(r.getDumpStatus());
        }
        return lines.toString();
    }

    private static String heapLine(MemoryReport r)
    {
        HeldSnapshot latest = r.getLatest();
        if (latest == null)
        {
            return "Live heap: waiting for the first snapshot";
        }
        String line = f("Live heap %,d MB of %,d MB", ByteUnits.toWholeMb(latest.getLiveHeapBytes()),
                ByteUnits.toWholeMb(r.getHeap().limitBytes()));
        if (!r.hasTrend())
        {
            return line;
        }
        double growth = r.getLiveHeapGrowth().getMbPerHour();
        if (!r.getLiveHeapGrowth().isGrowing())
        {
            return line + " · not growing";
        }
        double hours = r.hoursUntilFull();
        return line + f(" · growing %.0f MB/hour · full in about %s at this rate", growth, duration(hours));
    }

    /** How much of the heap is plugins at all; the rest is the client, Java and anything not traced to a plugin. */
    private static String pluginsLine(HeldSnapshot s)
    {
        double percent = s.getLiveHeapBytes() > 0 ? 100.0 * s.pluginBytes() / s.getLiveHeapBytes() : 0;
        return f("Plugins' own objects: %.1f MB, %.1f%% of the live heap", ByteUnits.toMb(s.pluginBytes()), percent);
    }

    private static String snapshotLine(MemoryReport r)
    {
        String next = "next at " + CLOCK.format(Instant.ofEpochMilli(r.getNextSnapshotAtMillis()));
        String progress = r.hasTrend()
                ? f("%d snapshots", r.getSnapshots())
                : f("%d of %d snapshots needed for trends", r.getSnapshots(), Growth.MIN_POINTS);
        HeldSnapshot latest = r.getLatest();
        String pause = latest == null ? "" : f(" · last one paused the client %.1f s", latest.getPauseMillis() / 1000.0);
        return progress + " · " + next + pause;
    }

    private static String duration(double hours)
    {
        if (hours < 1)
        {
            return f("%.0f min", Math.max(1, hours * 60));
        }
        return hours < 48 ? f("%.0f h", hours) : f("%.0f days", hours / 24);
    }

    private static String f(String format, Object... args)
    {
        return String.format(Locale.ROOT, format, args);
    }
}