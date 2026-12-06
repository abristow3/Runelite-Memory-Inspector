package com.allocprofiler.rates;

import com.allocprofiler.util.ByteUnits;
import java.util.Map;


record TotalsSnapshot(long nanos, Map<String, Long> bytesByOwner)
{
    TotalsSnapshot
    {
        bytesByOwner = Map.copyOf(bytesByOwner);
    }

    static TotalsSnapshot empty(long nanos)
    {
        return new TotalsSnapshot(nanos, Map.of());
    }

    long bytes(String owner)
    {
        return bytesByOwner.getOrDefault(owner, 0L);
    }

    double rateUntil(TotalsSnapshot later, String owner)
    {
        double seconds = (later.nanos - nanos) / 1e9;
        return ByteUnits.mbPerSecond(later.bytes(owner) - bytes(owner), seconds);
    }
}
