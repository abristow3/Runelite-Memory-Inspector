package com.allocprofiler.heap;

public record GcPauseStats(long count, long totalMs, long longestMs, double recentPercent)
{
}
