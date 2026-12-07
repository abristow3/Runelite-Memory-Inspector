package com.allocprofiler.memory;

import java.util.Optional;
import lombok.Value;

/**
 * Whole-client heap and GC figures at one moment.
 */
@Value
class HeapStats
{
	long usedBytes;
	long committedBytes;
	long maxBytes;
	/** Empty until the first collection has been seen. */
	Optional<HeapAfterGc> afterGc;
	GcPauseStats pauses;
	/** Names of the active collectors, e.g. "G1 Young Generation + G1 Old Generation". */
	String collectors;

	/** The heap's ceiling: the max if the JVM defines one, otherwise what is committed. */
	long limitBytes()
	{
		return maxBytes > 0 ? maxBytes : committedBytes;
	}

	double usedPercent()
	{
		long limit = limitBytes();
		return limit > 0 ? 100.0 * usedBytes / limit : 0;
	}
}
