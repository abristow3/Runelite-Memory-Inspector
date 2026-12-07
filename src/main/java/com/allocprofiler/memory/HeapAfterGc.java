package com.allocprofiler.memory;

import lombok.Value;

/**
 * Heap in use straight after collections: the most recent value and the
 * range seen since reset. A low point that creeps upward can mean a leak.
 */
@Value
class HeapAfterGc
{
	long lastBytes;
	long lowBytes;
	long highBytes;

	static HeapAfterGc first(long bytes)
	{
		return new HeapAfterGc(bytes, bytes, bytes);
	}

	HeapAfterGc including(long bytes)
	{
		return new HeapAfterGc(bytes, Math.min(lowBytes, bytes), Math.max(highBytes, bytes));
	}
}
