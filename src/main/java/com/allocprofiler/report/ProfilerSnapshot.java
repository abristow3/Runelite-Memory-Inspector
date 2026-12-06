package com.allocprofiler.report;

import com.allocprofiler.heap.HeapStats;
import com.allocprofiler.rates.PluginRates;
import com.allocprofiler.util.ByteUnits;
import java.util.List;

public record ProfilerSnapshot(
        List<PluginRates> plugins,
        double sessionSeconds,
        long allocatedBytes,
        HeapStats heap,
        int enabledPlugins)
{
    public ProfilerSnapshot
    {
        plugins = List.copyOf(plugins);
    }

    public double allocatedMb()
    {
        return ByteUnits.toMb(allocatedBytes);
    }

    public double sessionMbPerSecond()
    {
        return ByteUnits.mbPerSecond(allocatedBytes, sessionSeconds);
    }

    public double nowMbPerSecond()
    {
        return plugins.stream().mapToDouble(PluginRates::nowMbs).sum();
    }

    public double avgMbPerSecond()
    {
        return plugins.stream().mapToDouble(PluginRates::avgMbs).sum();
    }
}
