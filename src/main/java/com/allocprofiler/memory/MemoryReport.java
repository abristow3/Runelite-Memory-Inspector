package com.allocprofiler.memory;

import java.util.List;
import lombok.Value;

/**
 * Everything the Memory tab shows.
 */
@Value
class MemoryReport
{
    /** Every plugin holding memory: growing ones fastest first, then the rest by size. */
    List<PluginHeld> rows;
    int snapshots;
    /** Null before the first snapshot. */
    HeldSnapshot latest;
    Growth liveHeapGrowth;
    HeapStats heap;
    long nextSnapshotAtMillis;
    /** The latest heap dump's outcome, or empty. */
    String dumpStatus;

    boolean hasTrend()
    {
        return snapshots >= Growth.MIN_POINTS;
    }

    /** Hours until the live heap reaches the maximum at its current growth, or NaN if it isn't growing. */
    double hoursUntilFull()
    {
        double growth = liveHeapGrowth.getMbPerHour();
        if (latest == null || !liveHeapGrowth.isGrowing() || heap.getMaxBytes() <= 0)
        {
            return Double.NaN;
        }
        return ByteUnits.toMb(heap.getMaxBytes() - latest.getLiveHeapBytes()) / growth;
    }
}