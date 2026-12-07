package com.allocprofiler.memory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.Value;

/**
 * Memory held by each plugin at one moment, from a class histogram: the
 * plugin's own objects only (see {@link ClassHistogram}), so a lower bound.
 */
@Value
class HeldSnapshot
{
    long takenAtMillis;
    /** Heap in use straight after the histogram's full collection: the live heap. */
    long liveHeapBytes;
    /** How long the client was paused to take it. */
    long pauseMillis;
    Map<String, Long> bytesByOwner;
    Map<String, Long> objectsByOwner;

    static HeldSnapshot of(List<ClassUsage> histogram, PackageOwners owners, long takenAtMillis,
                           long liveHeapBytes, long pauseMillis)
    {
        Map<String, Long> bytes = new HashMap<>();
        Map<String, Long> objects = new HashMap<>();
        for (ClassUsage usage : histogram)
        {
            String ownerClass = ClassHistogram.ownerClass(usage.getClassName());
            Optional<String> owner = ownerClass.isEmpty() ? Optional.empty() : owners.ownerOf(ownerClass);
            owner.ifPresent(name ->
            {
                bytes.merge(name, usage.getBytes(), Long::sum);
                objects.merge(name, usage.getInstances(), Long::sum);
            });
        }
        return new HeldSnapshot(takenAtMillis, liveHeapBytes, pauseMillis, bytes, objects);
    }

    long bytes(String owner)
    {
        return bytesByOwner.getOrDefault(owner, 0L);
    }

    long objects(String owner)
    {
        return objectsByOwner.getOrDefault(owner, 0L);
    }

    /** The owner's held memory as a share of the live heap, in percent. */
    double heapPercent(String owner)
    {
        return liveHeapBytes > 0 ? 100.0 * bytes(owner) / liveHeapBytes : 0;
    }

    /** Everything held by plugins' own objects together. */
    long pluginBytes()
    {
        return bytesByOwner.values().stream().mapToLong(Long::longValue).sum();
    }
}