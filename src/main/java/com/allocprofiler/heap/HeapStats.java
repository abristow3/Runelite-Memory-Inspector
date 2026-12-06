package com.allocprofiler.heap;

import java.util.Optional;

public record HeapStats(
        long usedBytes,
        long committedBytes,
        long maxBytes,
        Optional<HeapAfterGc> afterGc,
        GcPauseStats pauses,
        String collectors)
{
    public long limitBytes()
    {
        return maxBytes > 0 ? maxBytes : committedBytes;
    }

    public double usedPercent()
    {
        long limit = limitBytes();
        return limit > 0 ? 100.0 * usedBytes / limit : 0;
    }
}
