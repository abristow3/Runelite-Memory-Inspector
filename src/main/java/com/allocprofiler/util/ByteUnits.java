package com.allocprofiler.util;

public final class ByteUnits
{
    public static final double BYTES_PER_MB = 1024.0 * 1024.0;

    public static final double MIN_RATE_INTERVAL_SECONDS = 0.5;

    private ByteUnits()
    {
    }

    public static double toMb(long bytes)
    {
        return bytes / BYTES_PER_MB;
    }

    public static long toWholeMb(long bytes)
    {
        return bytes >> 20;
    }

    public static double mbPerSecond(long bytes, double seconds)
    {
        return seconds < MIN_RATE_INTERVAL_SECONDS ? 0 : toMb(bytes) / seconds;
    }
}
