package com.allocprofiler.memory;

import java.util.List;
import lombok.Value;

/**
 * Everything one allocation tick produced: what the Allocations tab shows and
 * what an export writes.
 */
@Value
class AllocationReport
{
    /** Rows for the plugins shown: enabled ones, plus the unattributed and self rows. */
    List<PluginRates> plugins;
    double sessionSeconds;
    /** All allocation since reset, including hidden plugins. */
    long allocatedBytes;
    /** True when totals are calibrated against each thread's exact count. */
    boolean exactTotals;
    HeapStats heap;
    int enabledPlugins;

    double allocatedMb()
    {
        return ByteUnits.toMb(allocatedBytes);
    }

    double sessionMbPerSecond()
    {
        return ByteUnits.mbPerSecond(allocatedBytes, sessionSeconds);
    }

    /** Sum of the shown plugins' rates over the last tick. */
    double nowMbPerSecond()
    {
        return plugins.stream().mapToDouble(PluginRates::getNowMbs).sum();
    }

    /** Sum of the shown plugins' 20-second rates. */
    double avgMbPerSecond()
    {
        return plugins.stream().mapToDouble(PluginRates::getAvgMbs).sum();
    }
}