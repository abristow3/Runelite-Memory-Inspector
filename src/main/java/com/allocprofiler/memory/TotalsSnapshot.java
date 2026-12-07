package com.allocprofiler.memory;

import java.util.Map;
import lombok.Value;

/**
 * Cumulative bytes per owner at one instant. Rates come from the difference
 * between two snapshots.
 */
@Value
class TotalsSnapshot
{
	long nanos;
	Map<String, Long> bytesByOwner;

	static TotalsSnapshot empty(long nanos)
	{
		return new TotalsSnapshot(nanos, Map.of());
	}

	long bytes(String owner)
	{
		return bytesByOwner.getOrDefault(owner, 0L);
	}

	/** The owner's MB/s between this snapshot and a later one. */
	double rateUntil(TotalsSnapshot later, String owner)
	{
		double seconds = (later.nanos - nanos) / 1e9;
		return ByteUnits.mbPerSecond(later.bytes(owner) - bytes(owner), seconds);
	}
}
