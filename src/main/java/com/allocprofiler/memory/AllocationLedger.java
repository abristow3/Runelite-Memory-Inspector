package com.allocprofiler.memory;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe running totals of sampled bytes and event counts, per thread
 * and owner. Kept per thread so the totals can be calibrated against each
 * thread's exact allocation count.
 */
final class AllocationLedger
{
	private final Map<Long, Map<String, Account>> accounts = new ConcurrentHashMap<>();

	void credit(long threadId, String owner, long bytes)
	{
		accounts.computeIfAbsent(threadId, k -> new ConcurrentHashMap<>())
			.computeIfAbsent(owner, k -> new Account())
			.credit(bytes);
	}

	/** A copy of every thread's per-owner totals at this moment. */
	Map<Long, Map<String, AllocationTotals>> snapshot()
	{
		Map<Long, Map<String, AllocationTotals>> out = new HashMap<>();
		accounts.forEach((thread, owners) ->
		{
			Map<String, AllocationTotals> copy = new HashMap<>();
			owners.forEach((owner, account) -> copy.put(owner, account.totals()));
			out.put(thread, copy);
		});
		return out;
	}

	/** Events recorded while this runs may be lost, which is harmless. */
	void clear()
	{
		accounts.clear();
	}

	private static final class Account
	{
		private final LongAdder bytes = new LongAdder();
		private final LongAdder events = new LongAdder();

		void credit(long amount)
		{
			bytes.add(amount);
			events.increment();
		}

		AllocationTotals totals()
		{
			return new AllocationTotals(bytes.sum(), events.sum());
		}
	}
}
