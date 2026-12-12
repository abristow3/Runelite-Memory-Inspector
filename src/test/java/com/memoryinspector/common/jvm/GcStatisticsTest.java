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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GcStatisticsTest
{
	@Test
	public void tracksAfterGcRange()
	{
		GcStatistics stats = new GcStatistics(0);
		stats.recordPause(1_000, 5, 300);
		stats.recordPause(2_000, 5, 100);
		stats.recordPause(3_000, 5, 200);
		assertEquals(new HeapAfterGc(200, 100, 300), stats.afterGc().get());
	}

	@Test
	public void recentPercentUsesElapsedTimeBeforeFirstMinute()
	{
		GcStatistics stats = new GcStatistics(0);
		stats.recordPause(5_000, 100, 0);
		// 100ms paused out of 10s so far.
		assertEquals(1.0, stats.pauseStats(10_000).getRecentPercent(), 1e-9);
	}

	@Test
	public void oldPausesLeaveRecentWindowButStayInTotals()
	{
		GcStatistics stats = new GcStatistics(0);
		stats.recordPause(1_000, 50, 0);
		GcPauseStats later = stats.pauseStats(1_000 + GcStatistics.RECENT_WINDOW_MS + 1);
		assertEquals(0.0, later.getRecentPercent(), 1e-9);
		assertEquals(1, later.getCount());
		assertEquals(50, later.getTotalMs());
	}

	@Test
	public void resetClearsEverything()
	{
		GcStatistics stats = new GcStatistics(0);
		stats.recordPause(1_000, 50, 10);
		stats.reset(2_000);
		assertTrue(stats.afterGc().isEmpty());
		assertEquals(0, stats.pauseStats(3_000).getCount());
	}

	@Test
	public void concurrentCyclesAreNotPauses()
	{
		assertTrue(HeapMonitor.isStopTheWorld("G1 Young Generation", "end of minor GC"));
		assertTrue(!HeapMonitor.isStopTheWorld("G1 Concurrent GC", "end of concurrent GC pause"));
		assertTrue(!HeapMonitor.isStopTheWorld("ZGC Major Cycles", "end of GC cycle"));
	}
}
