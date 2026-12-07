package com.allocprofiler.memory;

import lombok.Value;

/**
 * Stop-the-world pause figures since reset.
 */
@Value
class GcPauseStats
{
	long count;
	long totalMs;
	long longestMs;
	/** Share of the last minute spent paused. */
	double recentPercent;
}
