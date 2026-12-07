package com.allocprofiler.memory;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.function.ToLongFunction;

/**
 * Keeps recent held-memory snapshots and ranks plugins by how steadily
 * their held memory grows. Not thread-safe: use from one thread.
 */
final class HeldMemoryTracker
{
    /** Snapshots kept, for the latest readings and the log. */
    static final int MAX_SNAPSHOTS = 48;
    /**
     * Trends are fitted over only this many recent snapshots, so growth that
     * starts mid-session (a leak triggered by some activity) isn't averaged
     * down by the flat stretch before it, and early readings taken while the
     * client was still loading drop out.
     */
    static final int TREND_SNAPSHOTS = 6;
    private static final double MS_PER_HOUR = 3_600_000.0;

    private final Deque<HeldSnapshot> history = new ArrayDeque<>();

    void add(HeldSnapshot snapshot)
    {
        history.addLast(snapshot);
        while (history.size() > MAX_SNAPSHOTS)
        {
            history.removeFirst();
        }
    }

    void clear()
    {
        history.clear();
    }

    int size()
    {
        return history.size();
    }

    Optional<HeldSnapshot> latest()
    {
        return Optional.ofNullable(history.peekLast());
    }

    /** How fast the whole live heap is growing. */
    Growth liveHeapGrowth()
    {
        return fit(HeldSnapshot::getLiveHeapBytes);
    }

    /**
     * Plugins that are growing, fastest first, then the rest by how much they
     * hold. Before there is a trend, everything is ordered by how much it holds.
     */
    List<PluginHeld> ranked()
    {
        HeldSnapshot latest = history.peekLast();
        if (latest == null)
        {
            return List.of();
        }
        List<PluginHeld> rows = new ArrayList<>();
        for (String owner : latest.getBytesByOwner().keySet())
        {
            rows.add(new PluginHeld(owner, ByteUnits.toMb(latest.bytes(owner)), latest.heapPercent(owner),
                    latest.objects(owner), fit(s -> s.bytes(owner))));
        }
        Comparator<PluginHeld> bySize = Comparator.comparingDouble(PluginHeld::getHeldMb);
        Comparator<PluginHeld> growing = Comparator.comparing((PluginHeld r) -> r.getGrowth().isGrowing());
        Comparator<PluginHeld> byGrowth = Comparator.comparingDouble((PluginHeld r) ->
                r.getGrowth().isGrowing() ? r.getGrowth().getMbPerHour() : 0);
        rows.sort(growing.thenComparing(byGrowth).thenComparing(bySize).reversed());
        return List.copyOf(rows);
    }

    private Growth fit(ToLongFunction<HeldSnapshot> bytes)
    {
        List<HeldSnapshot> recent = recent();
        if (recent.isEmpty())
        {
            return Growth.none();
        }
        HeldSnapshot first = recent.get(0);
        double[] hours = new double[recent.size()];
        double[] mb = new double[recent.size()];
        int i = 0;
        for (HeldSnapshot s : recent)
        {
            hours[i] = (s.getTakenAtMillis() - first.getTakenAtMillis()) / MS_PER_HOUR;
            mb[i] = ByteUnits.toMb(bytes.applyAsLong(s));
            i++;
        }
        return Growth.fit(hours, mb);
    }

    private List<HeldSnapshot> recent()
    {
        List<HeldSnapshot> all = new ArrayList<>(history);
        return all.subList(Math.max(0, all.size() - TREND_SNAPSHOTS), all.size());
    }
}