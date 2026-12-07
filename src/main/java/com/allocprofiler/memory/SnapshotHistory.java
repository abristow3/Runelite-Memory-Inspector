package com.allocprofiler.memory;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * The most recent snapshots, one per tick, oldest first. Early in a session
 * it holds fewer than the full window, and lookups clamp to the oldest.
 */
final class SnapshotHistory
{
	private final int capacity;
	private final Deque<TotalsSnapshot> snapshots = new ArrayDeque<>();

	/**
	 * @param windowTicks the longest look-back needed; one extra snapshot is
	 *                    kept so a full window has both ends
	 */
	SnapshotHistory(int windowTicks)
	{
		this.capacity = windowTicks + 1;
	}

	/** Clears the history and starts it from an all-zero snapshot. */
	void restart(long nanos)
	{
		snapshots.clear();
		snapshots.addLast(TotalsSnapshot.empty(nanos));
	}

	void add(TotalsSnapshot snapshot)
	{
		snapshots.addLast(snapshot);
		while (snapshots.size() > capacity)
		{
			snapshots.removeFirst();
		}
	}

	TotalsSnapshot latest()
	{
		return snapshots.getLast();
	}

	TotalsSnapshot oldest()
	{
		return snapshots.getFirst();
	}

	/** The snapshot this many ticks before the latest, or the oldest if there are fewer. */
	TotalsSnapshot ticksBeforeLatest(int ticks)
	{
		Iterator<TotalsSnapshot> newestFirst = snapshots.descendingIterator();
		TotalsSnapshot result = newestFirst.next();
		for (int i = 0; i < ticks && newestFirst.hasNext(); i++)
		{
			result = newestFirst.next();
		}
		return result;
	}
}
