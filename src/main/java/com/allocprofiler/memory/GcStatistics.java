package com.allocprofiler.memory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * Accumulates pause and after-GC figures. Times are passed in rather than
 * read from a clock, so the arithmetic can be tested directly.
 */
final class GcStatistics
{
	static final long RECENT_WINDOW_MS = 60_000;

	private static final class Pause
	{
		private final long endMs;
		private final long durationMs;

		Pause(long endMs, long durationMs)
		{
			this.endMs = endMs;
			this.durationMs = durationMs;
		}
	}

	private final Deque<Pause> recentPauses = new ArrayDeque<>();
	private long windowStartMs;
	private long count;
	private long totalMs;
	private long longestMs;
	private HeapAfterGc afterGc;

	GcStatistics(long nowMs)
	{
		reset(nowMs);
	}

	synchronized void recordPause(long endMs, long durationMs, long heapAfterBytes)
	{
		count++;
		totalMs += durationMs;
		longestMs = Math.max(longestMs, durationMs);
		recentPauses.addLast(new Pause(endMs, durationMs));
		prune(endMs);
		afterGc = afterGc == null ? HeapAfterGc.first(heapAfterBytes) : afterGc.including(heapAfterBytes);
	}

	synchronized Optional<HeapAfterGc> afterGc()
	{
		return Optional.ofNullable(afterGc);
	}

	synchronized GcPauseStats pauseStats(long nowMs)
	{
		prune(nowMs);
		long recentMs = 0;
		for (Pause pause : recentPauses)
		{
			recentMs += pause.durationMs;
		}
		// Before a full minute has passed, measure against the time so far.
		long window = Math.max(1, Math.min(RECENT_WINDOW_MS, nowMs - windowStartMs));
		return new GcPauseStats(count, totalMs, longestMs, 100.0 * recentMs / window);
	}

	synchronized void reset(long nowMs)
	{
		windowStartMs = nowMs;
		recentPauses.clear();
		count = 0;
		totalMs = 0;
		longestMs = 0;
		afterGc = null;
	}

	private void prune(long nowMs)
	{
		while (!recentPauses.isEmpty() && recentPauses.peekFirst().endMs < nowMs - RECENT_WINDOW_MS)
		{
			recentPauses.removeFirst();
		}
	}
}
