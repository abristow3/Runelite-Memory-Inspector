package com.allocprofiler.memory;

import lombok.Value;

/**
 * One row of the Memory tab: what a plugin holds now and how it is growing.
 */
@Value
class PluginHeld
{
    String name;
    double heldMb;
    /** Held memory as a share of the live heap, in percent. */
    double heapPercent;
    long objects;
    Growth growth;
}