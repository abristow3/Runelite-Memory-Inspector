package com.allocprofiler.heap;


public record HeapAfterGc(long lastBytes, long lowBytes, long highBytes)
{
    static HeapAfterGc first(long bytes)
    {
        return new HeapAfterGc(bytes, bytes, bytes);
    }

    HeapAfterGc including(long bytes)
    {
        return new HeapAfterGc(bytes, Math.min(lowBytes, bytes), Math.max(highBytes, bytes));
    }
}
