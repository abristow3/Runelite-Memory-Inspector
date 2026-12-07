package com.allocprofiler.memory;

/**
 * Byte-count conversions shared across the inspector.
 */
final class ByteUnits
{
	static final double BYTES_PER_MB = 1024.0 * 1024.0;

	/**
	 * Rates over shorter intervals than this are reported as zero. A single
	 * TLAB credited a few milliseconds after a reset would otherwise read as
	 * a spike of hundreds of MB/s and become the plugin's permanent peak.
	 */
	static final double MIN_RATE_INTERVAL_SECONDS = 0.5;

	private ByteUnits()
	{
	}

	static double toMb(long bytes)
	{
		return bytes / BYTES_PER_MB;
	}

	/** Whole megabytes, rounded down. */
	static long toWholeMb(long bytes)
	{
		return bytes >> 20;
	}

	/** MB per second, or zero if the interval is too short to be meaningful. */
	static double mbPerSecond(long bytes, double seconds)
	{
		return seconds < MIN_RATE_INTERVAL_SECONDS ? 0 : toMb(bytes) / seconds;
	}
}
