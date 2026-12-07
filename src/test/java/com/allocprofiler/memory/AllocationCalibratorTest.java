package com.allocprofiler.memory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.Test;

public class AllocationCalibratorTest
{
	private static final long CLIENT_THREAD = 1;

	/** A counter whose figures the test sets directly. */
	private static final class FakeCounter implements ThreadAllocationCounter
	{
		final Map<Long, Long> exact = new HashMap<>();

		@Override
		public long[] allocatedBytes(long[] threadIds)
		{
			long[] out = new long[threadIds.length];
			for (int i = 0; i < threadIds.length; i++)
			{
				out[i] = exact.getOrDefault(threadIds[i], -1L);
			}
			return out;
		}

		@Override
		public long[] liveThreadIds()
		{
			return exact.keySet().stream().mapToLong(Long::longValue).toArray();
		}
	}

	private final FakeCounter counter = new FakeCounter();

	@Test
	public void splitsExactBytesBySampledProportions()
	{
		counter.exact.put(CLIENT_THREAD, 0L);
		AllocationCalibrator calibrator = new AllocationCalibrator(Optional.of(counter));

		counter.exact.put(CLIENT_THREAD, 1000L);
		Map<String, AllocationTotals> totals = calibrator.update(sampled(Map.of("A", 300L, "B", 100L)));

		assertEquals(750, totals.get("A").getBytes());
		assertEquals(250, totals.get("B").getBytes());
		assertTrue(calibrator.isExact());
	}

	@Test
	public void countsOnlyBytesSinceReset()
	{
		counter.exact.put(CLIENT_THREAD, 5_000L);
		AllocationCalibrator calibrator = new AllocationCalibrator(Optional.of(counter));

		counter.exact.put(CLIENT_THREAD, 5_400L);
		assertEquals(400, calibrator.update(sampled(Map.of("A", 64L))).get("A").getBytes());
	}

	@Test
	public void bytesWithoutSamplesWaitForTheNextSample()
	{
		counter.exact.put(CLIENT_THREAD, 0L);
		AllocationCalibrator calibrator = new AllocationCalibrator(Optional.of(counter));

		counter.exact.put(CLIENT_THREAD, 600L);
		calibrator.update(sampled(Map.of()));
		counter.exact.put(CLIENT_THREAD, 1000L);
		Map<String, AllocationTotals> totals = calibrator.update(sampled(Map.of("A", 10L)));

		assertEquals(1000, totals.get("A").getBytes());
	}

	@Test
	public void endedThreadsLeftoverGoesToUnattributed()
	{
		counter.exact.put(CLIENT_THREAD, 0L);
		AllocationCalibrator calibrator = new AllocationCalibrator(Optional.of(counter));
		counter.exact.put(CLIENT_THREAD, 500L);
		calibrator.update(sampled(Map.of()));

		counter.exact.remove(CLIENT_THREAD);
		Map<String, AllocationTotals> totals = Map.of();
		for (int i = 0; i <= AllocationCalibrator.ENDED_THREAD_GRACE_TICKS; i++)
		{
			totals = calibrator.update(sampled(Map.of()));
		}
		assertEquals(500, totals.get(StackAttributor.UNATTRIBUTED).getBytes());
	}

	@Test
	public void totalsNeverShrink()
	{
		counter.exact.put(CLIENT_THREAD, 0L);
		AllocationCalibrator calibrator = new AllocationCalibrator(Optional.of(counter));

		counter.exact.put(CLIENT_THREAD, 1000L);
		long first = calibrator.update(sampled(Map.of("A", 900L, "B", 100L))).get("A").getBytes();
		// B suddenly dominates the samples; A's running total must not drop.
		counter.exact.put(CLIENT_THREAD, 2000L);
		long second = calibrator.update(sampled(Map.of("A", 910L, "B", 1100L))).get("A").getBytes();

		assertTrue(second >= first);
	}

	@Test
	public void withoutACounterSampledTotalsPassThrough()
	{
		AllocationCalibrator calibrator = new AllocationCalibrator(Optional.empty());
		assertFalse(calibrator.isExact());
		assertEquals(300, calibrator.update(sampled(Map.of("A", 300L))).get("A").getBytes());
	}

	/** Cumulative sampled bytes on the client thread, one event per owner. */
	private static Map<Long, Map<String, AllocationTotals>> sampled(Map<String, Long> bytesByOwner)
	{
		Map<String, AllocationTotals> owners = new HashMap<>();
		bytesByOwner.forEach((owner, bytes) -> owners.put(owner, new AllocationTotals(bytes, 1)));
		return Map.of(CLIENT_THREAD, owners);
	}
}
