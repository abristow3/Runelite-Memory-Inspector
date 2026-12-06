package com.allocprofiler.rates;

import com.allocprofiler.sampling.AllocationTotals;
import com.allocprofiler.util.ByteUnits;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RateTracker
{
    public static final int AVG_WINDOW_SECONDS = 10;
    public static final int PEAK_WINDOW_SECONDS = 5;

    private final SnapshotHistory history = new SnapshotHistory(AVG_WINDOW_SECONDS);
    private final Map<String, Double> peaks = new HashMap<>();
    private long sessionStartNanos;

    public RateTracker(long nowNanos)
    {
        reset(nowNanos);
    }

    public void reset(long nowNanos)
    {
        sessionStartNanos = nowNanos;
        history.restart(nowNanos);
        peaks.clear();
    }

    public double sessionSeconds(long nowNanos)
    {
        return (nowNanos - sessionStartNanos) / 1e9;
    }

    public List<PluginRates> update(Map<String, AllocationTotals> totals, long nowNanos)
    {
        TotalsSnapshot previous = history.latest();
        TotalsSnapshot current = new TotalsSnapshot(nowNanos, bytesByOwner(totals));
        history.add(current);
        TotalsSnapshot avgStart = history.oldest();
        TotalsSnapshot peakStart = history.ticksBeforeLatest(PEAK_WINDOW_SECONDS);

        long grandTotal = current.bytesByOwner().values().stream().mapToLong(Long::longValue).sum();
        double sessionSeconds = sessionSeconds(nowNanos);

        List<PluginRates> rates = new ArrayList<>(totals.size());
        totals.forEach((owner, t) ->
        {
            double avg = avgStart.rateUntil(current, owner);
            double peak = peaks.merge(owner, Math.max(peakStart.rateUntil(current, owner), avg), Math::max);
            rates.add(new PluginRates(
                    owner,
                    previous.rateUntil(current, owner),
                    avg,
                    peak,
                    ByteUnits.mbPerSecond(t.bytes(), sessionSeconds),
                    ByteUnits.toMb(t.bytes()),
                    grandTotal > 0 ? 100.0 * t.bytes() / grandTotal : 0,
                    t.events()));
        });
        return rates;
    }

    private static Map<String, Long> bytesByOwner(Map<String, AllocationTotals> totals)
    {
        Map<String, Long> bytes = new HashMap<>();
        totals.forEach((owner, t) -> bytes.put(owner, t.bytes()));
        return bytes;
    }
}
