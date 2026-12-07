package com.allocprofiler.memory;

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
