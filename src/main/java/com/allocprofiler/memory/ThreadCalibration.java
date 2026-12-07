package com.allocprofiler.memory;

import java.util.HashMap;
import java.util.Map;

/**
 * One thread's calibration state: its exact byte count at the last tick, the
 * sampled totals seen so far, and exact bytes not yet handed out.
 *
 * <p>Exact counts are read instantly but JFR events arrive up to a second
 * late, so a tick can have exact bytes and no samples to split them by.
 * Those bytes wait as "pending" until samples arrive.
 */
final class ThreadCalibration
{
	private final Map<String, Long> lastSampled = new HashMap<>();
	private long lastExact;
	private boolean exactKnown;
	private boolean ended;
	private long pending;
	private int ticksSinceEnd;

	/**
	 * @param exactAtStart the thread's exact count when calibration started,
	 *                     or empty if it started later (counted from zero)
	 */
	ThreadCalibration(Long exactAtStart)
	{
		this.lastExact = exactAtStart == null ? 0 : exactAtStart;
	}

	/** Takes the thread's current exact count; -1 means the thread has ended. */
	void observeExact(long exactNow)
	{
		if (exactNow < 0)
		{
			ended = true;
			return;
		}
		exactKnown = true;
		pending += Math.max(0, exactNow - lastExact);
		lastExact = exactNow;
	}

	/** The sampled bytes per owner since the last call, from cumulative totals. */
	Map<String, Long> sampledSinceLastTick(Map<String, AllocationTotals> cumulative)
	{
		Map<String, Long> deltas = new HashMap<>();
		cumulative.forEach((owner, totals) ->
		{
			long delta = totals.getBytes() - lastSampled.getOrDefault(owner, 0L);
			lastSampled.put(owner, totals.getBytes());
			if (delta > 0)
			{
				deltas.put(owner, delta);
			}
		});
		return deltas;
	}

	/** False if the thread ended before its exact count could be read. */
	boolean exactKnown()
	{
		return exactKnown;
	}

	/** Hands out all pending bytes and clears them. */
	long takePending()
	{
		long taken = pending;
		pending = 0;
		return taken;
	}

	/**
	 * Called on a tick with no new samples. A live thread keeps its pending
	 * bytes until its next sample, however long that takes; an ended thread
	 * will get no more, so this counts the ticks since it ended.
	 */
	int ticksWaitingSinceEnd()
	{
		return ended && pending > 0 ? ++ticksSinceEnd : 0;
	}
}
