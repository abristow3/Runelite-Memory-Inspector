package com.allocprofiler.memory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns cumulative per-owner totals, fed once per tick, into now / average /
 * peak / session rates. Not thread-safe: call from one thread, or synchronise.
 */
final class RateTracker
{
    /**
     * Figures update once per tick. Each tick switches JFR recordings, which
     * costs about 2.5 MB of garbage and a few milliseconds of pause, so ticks
     * are spaced out: at 5 seconds the inspector's own allocation is about
     * 1 MB/s, against 2.8 MB/s at 2 seconds in a real client.
     */
    static final int TICK_SECONDS = 5;
    /** "Avg" is the plain rate over this many ticks (20 seconds). */
    static final int AVG_WINDOW_TICKS = 4;
    /**
     * Peak rates are measured over this many ticks (5 seconds), long enough
     * that a single TLAB-sized credit doesn't read as a spike. Including the
     * average when updating the peak keeps peak at or above avg.
     */
    static final int PEAK_WINDOW_TICKS = 1;

    private final SnapshotHistory history = new SnapshotHistory(AVG_WINDOW_TICKS);
    /** Kept for every owner, visible or not, so re-enabling a plugin keeps its peak. */
    private final Map<String, Double> peaks = new HashMap<>();
    private long sessionStartNanos;

    RateTracker(long nowNanos)
    {
        reset(nowNanos);
    }

    void reset(long nowNanos)
    {
        sessionStartNanos = nowNanos;
        history.restart(nowNanos);
        peaks.clear();
    }

    double sessionSeconds(long nowNanos)
    {
        return (nowNanos - sessionStartNanos) / 1e9;
    }

    /** Records this tick's totals and returns every owner's rates. */
    List<PluginRates> update(Map<String, AllocationTotals> totals, long nowNanos)
    {
        TotalsSnapshot previous = history.latest();
        TotalsSnapshot current = new TotalsSnapshot(nowNanos, bytesByOwner(totals));
        history.add(current);
        TotalsSnapshot avgStart = history.oldest();
        TotalsSnapshot peakStart = history.ticksBeforeLatest(PEAK_WINDOW_TICKS);

        long grandTotal = current.getBytesByOwner().values().stream().mapToLong(Long::longValue).sum();
        double sessionSeconds = sessionSeconds(nowNanos);

        List<PluginRates> rates = new ArrayList<>(totals.size());
        totals.forEach((owner, t) ->
        {
            double avg = avgStart.rateUntil(current, owner);
            // Including avg covers the first seconds, before a full peak window exists.
            double peak = peaks.merge(owner, Math.max(peakStart.rateUntil(current, owner), avg), Math::max);
            rates.add(new PluginRates(
                    owner,
                    previous.rateUntil(current, owner),
                    avg,
                    peak,
                    ByteUnits.mbPerSecond(t.getBytes(), sessionSeconds),
                    ByteUnits.toMb(t.getBytes()),
                    grandTotal > 0 ? 100.0 * t.getBytes() / grandTotal : 0,
                    t.getEvents()));
        });
        return rates;
    }

    private static Map<String, Long> bytesByOwner(Map<String, AllocationTotals> totals)
    {
        Map<String, Long> bytes = new HashMap<>();
        totals.forEach((owner, t) -> bytes.put(owner, t.getBytes()));
        return bytes;
    }
}