package com.allocprofiler.memory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class RateTrackerTest
{
	private static final long SECOND = 1_000_000_000L;
	private static final long MB = (long) ByteUnits.BYTES_PER_MB;

	@Test
	public void steadyAllocationGivesEqualNowAvgAndPeak()
	{
		RateTracker tracker = new RateTracker(0);
		PluginRates last = null;
		for (int s = 1; s <= 12; s++)
		{
			last = only(tracker.update(Map.of("A", new AllocationTotals(s * 2 * MB, s)), s * SECOND));
		}
		assertEquals(2.0, last.getNowMbs(), 1e-9);
		assertEquals(2.0, last.getAvgMbs(), 1e-9);
		assertEquals(2.0, last.getPeakMbs(), 1e-9);
		assertEquals(2.0, last.getSessionMbs(), 1e-9);
		assertEquals(100.0, last.getSharePct(), 1e-9);
	}

	@Test
	public void peakNeverFallsBelowAvg()
	{
		RateTracker tracker = new RateTracker(0);
		long bytes = 0;
		for (int s = 1; s <= 30; s++)
		{
			bytes += (s % 7 == 0 ? 50 : 1) * MB;
			PluginRates r = only(tracker.update(Map.of("A", new AllocationTotals(bytes, s)), s * SECOND));
			assertTrue("second " + s, r.getPeakMbs() >= r.getAvgMbs() - 1e-9);
		}
	}

	@Test
	public void updateRightAfterResetDoesNotRecordASpike()
	{
		RateTracker tracker = new RateTracker(0);
		tracker.reset(10 * SECOND);
		PluginRates r = only(tracker.update(Map.of("A", new AllocationTotals(2 * MB, 1)), 10 * SECOND + SECOND / 100));
		assertEquals(0.0, r.getPeakMbs(), 1e-9);
	}

	private static PluginRates only(List<PluginRates> rows)
	{
		assertEquals(1, rows.size());
		return rows.get(0);
	}
}
