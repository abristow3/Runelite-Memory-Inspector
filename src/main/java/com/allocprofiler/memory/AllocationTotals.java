package com.allocprofiler.memory;

import lombok.Value;

/**
 * Cumulative allocation figures for one owner since the last reset.
 */
@Value
class AllocationTotals
{
	/** Bytes credited to the owner. */
	long bytes;
	/** JFR events credited; few events means a rough estimate. */
	long events;
}
