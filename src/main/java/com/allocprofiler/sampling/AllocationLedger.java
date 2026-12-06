package com.allocprofiler.sampling;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

final class AllocationLedger
{
    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    void credit(String owner, long bytes)
    {
        accounts.computeIfAbsent(owner, k -> new Account()).credit(bytes);
    }

    Map<String, AllocationTotals> snapshot()
    {
        Map<String, AllocationTotals> out = new HashMap<>();
        accounts.forEach((owner, account) -> out.put(owner, account.totals()));
        return out;
    }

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
