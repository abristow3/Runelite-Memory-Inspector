/*
 * Copyright (c) 2026, Alex Bristow <https://github.com/abristow3>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.memoryinspector.common.jvm;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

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
