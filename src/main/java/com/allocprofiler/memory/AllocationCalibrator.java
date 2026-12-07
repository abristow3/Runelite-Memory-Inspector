package com.allocprofiler.memory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Corrects sampled totals with each thread's exact allocation count.
 *
 * <p>JFR samples say roughly how a thread's allocation splits between plugins;
 * the JVM's per-thread counter says exactly how much the thread allocated.
 * Each tick, a thread's exact new bytes are split between owners in proportion
 * to that thread's new samples. Totals are then exact per thread, and only the
 * split within a shared thread is estimated. Running totals only ever grow, so
 * rates computed from them are never negative.
 *
 * <p>If the JVM can't count per-thread allocation, sampled totals pass through
 * unchanged. Not thread-safe: call from one thread.
 */
final class AllocationCalibrator
{
	/** Ticks an ended thread's leftover bytes wait for late samples before going to unattributed. */
	static final int ENDED_THREAD_GRACE_TICKS = 3;

	private final ThreadAllocationCounter counter;
	private final Map<Long, ThreadCalibration> threads = new HashMap<>();
	private final Map<String, Double> bytesByOwner = new HashMap<>();
	private Map<Long, Long> exactAtReset = Map.of();

	AllocationCalibrator(Optional<ThreadAllocationCounter> counter)
	{
		this.counter = counter.orElse(null);
		reset();
	}

	/** True when byte totals are calibrated, false when they are sampled estimates. */
	boolean isExact()
	{
		return counter != null;
	}

	void reset()
	{
		threads.clear();
		bytesByOwner.clear();
		exactAtReset = counter == null ? Map.of() : readExact(counter.liveThreadIds());
	}

	/**
	 * @param sampled cumulative sampled totals since reset: thread id to owner to totals
	 * @return cumulative totals per owner since reset, calibrated where possible
	 */
	Map<String, AllocationTotals> update(Map<Long, Map<String, AllocationTotals>> sampled)
	{
		if (counter == null)
		{
			return combine(sampled, false);
		}
		Map<Long, Long> exactNow = readExact(sampled.keySet().stream()
				.mapToLong(Long::longValue).filter(id -> id != AllocationSampler.NO_THREAD).toArray());

		sampled.forEach((threadId, owners) ->
		{
			ThreadCalibration thread = threads.computeIfAbsent(threadId,
					id -> new ThreadCalibration(exactAtReset.get(id)));
			Map<String, Long> newSamples = thread.sampledSinceLastTick(owners);
			thread.observeExact(exactNow.getOrDefault(threadId, -1L));
			distribute(thread, newSamples);
		});
		return combine(sampled, true);
	}

	private void distribute(ThreadCalibration thread, Map<String, Long> newSamples)
	{
		if (!thread.exactKnown())
		{
			// Ended before it could be counted, or not a Java thread: samples are all we have.
			newSamples.forEach((owner, bytes) -> credit(owner, bytes));
			return;
		}
		long sampledBytes = newSamples.values().stream().mapToLong(Long::longValue).sum();
		if (sampledBytes > 0)
		{
			double exact = thread.takePending();
			newSamples.forEach((owner, bytes) -> credit(owner, exact * bytes / sampledBytes));
		}
		else if (thread.ticksWaitingSinceEnd() > ENDED_THREAD_GRACE_TICKS)
		{
			credit(StackAttributor.UNATTRIBUTED, thread.takePending());
		}
	}

	private void credit(String owner, double bytes)
	{
		bytesByOwner.merge(owner, bytes, Double::sum);
	}

	/**
	 * Per-owner totals across all threads. Event counts are always the sampled
	 * ones; bytes are the calibrated figures when {@code calibrated}, else the
	 * sampled sums.
	 */
	private Map<String, AllocationTotals> combine(Map<Long, Map<String, AllocationTotals>> sampled,
												boolean calibrated)
	{
		Map<String, AllocationTotals> sums = new HashMap<>();
		sampled.values().forEach(owners -> owners.forEach((owner, t) -> sums.merge(owner, t,
				(a, b) -> new AllocationTotals(a.getBytes() + b.getBytes(), a.getEvents() + b.getEvents()))));
		if (!calibrated)
		{
			return sums;
		}

		Map<String, AllocationTotals> out = new HashMap<>();
		bytesByOwner.forEach((owner, bytes) ->
		{
			long events = sums.containsKey(owner) ? sums.get(owner).getEvents() : 0;
			out.put(owner, new AllocationTotals(Math.round(bytes), events));
		});
		return out;
	}

	private Map<Long, Long> readExact(long[] ids)
	{
		long[] bytes = counter.allocatedBytes(ids);
		Map<Long, Long> out = new HashMap<>();
		for (int i = 0; i < ids.length; i++)
		{
			out.put(ids[i], bytes[i]);
		}
		return out;
	}
}
