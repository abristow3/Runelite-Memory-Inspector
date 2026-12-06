package com.allocprofiler.sampling;

import java.time.Duration;
import java.util.Map;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingStream;

public final class AllocationSampler implements AutoCloseable
{
    private static final String IN_NEW_TLAB = "jdk.ObjectAllocationInNewTLAB";
    private static final String OUTSIDE_TLAB = "jdk.ObjectAllocationOutsideTLAB";
    private static final Duration MAX_AGE = Duration.ofSeconds(10);

    private final StackAttributor attributor;
    private final AllocationLedger ledger = new AllocationLedger();
    private RecordingStream stream;

    public AllocationSampler(Map<String, String> packageToName)
    {
        this.attributor = new StackAttributor(packageToName);
    }

    public synchronized void start()
    {
        if (stream != null)
        {
            return;
        }
        stream = new RecordingStream();
        stream.enable(IN_NEW_TLAB).withStackTrace();
        stream.enable(OUTSIDE_TLAB).withStackTrace();
        stream.setMaxAge(MAX_AGE);

        // A new-TLAB event stands for the whole TLAB it opened
        // outside-TLAB event is one exact allocation.
        stream.onEvent(IN_NEW_TLAB, e -> record(e, e.getLong("tlabSize")));
        stream.onEvent(OUTSIDE_TLAB, e -> record(e, e.getLong("allocationSize")));
        stream.startAsync();
    }

    // Cumulative totals per owner since the last reset.
    public Map<String, AllocationTotals> totals()
    {
        return ledger.snapshot();
    }

    public void reset()
    {
        ledger.clear();
    }

    @Override
    public synchronized void close()
    {
        if (stream != null)
        {
            stream.close();
            stream = null;
        }
    }

    private void record(RecordedEvent event, long bytes)
    {
        ledger.credit(attributor.attribute(event.getStackTrace()), bytes);
    }
}
