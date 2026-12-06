package com.allocprofiler.rates;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

final class SnapshotHistory
{
    private final int capacity;
    private final Deque<TotalsSnapshot> snapshots = new ArrayDeque<>();

    SnapshotHistory(int windowTicks)
    {
        this.capacity = windowTicks + 1;
    }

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
