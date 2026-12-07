package com.allocprofiler.memory;

/**
 * Decides when to take an automatic heap dump: once, when memory still in
 * use after a collection passes a share of the heap maximum. That is the
 * point where an out-of-memory crash is close and the culprit is still in
 * memory to be found.
 */
final class AutoDumpPolicy
{
	private boolean fired;

	/**
	 * @param thresholdPercent share of the heap maximum, e.g. 90
	 */
	synchronized boolean shouldDump(boolean enabled, int thresholdPercent, HeapStats heap)
	{
		if (!enabled || fired || heap.getMaxBytes() <= 0 || !heap.getAfterGc().isPresent())
		{
			return false;
		}
		long afterGc = heap.getAfterGc().get().getLastBytes();
		return afterGc * 100 >= (long) thresholdPercent * heap.getMaxBytes();
	}

	/** Called once a dump was attempted, whether it worked or not, so it isn't retried in a loop. */
	synchronized void markFired()
	{
		fired = true;
	}

	synchronized boolean hasFired()
	{
		return fired;
	}
}
