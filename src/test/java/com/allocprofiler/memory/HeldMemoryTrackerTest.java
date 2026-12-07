package com.allocprofiler.memory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.Test;

public class HeldMemoryTrackerTest
{
    private static final long MB = 1 << 20;
    private static final long TEN_MINUTES = 600_000;
    private static final long FIVE_MINUTES = 300_000;

    @Test
    public void straightLineGrowthIsMeasuredAndSteady()
    {
        Growth g = Growth.fit(new double[]{0, 1, 2, 3}, new double[]{100, 110, 120, 130});
        assertEquals(10, g.getMbPerHour(), 1e-9);
        assertEquals(1, g.getSteadiness(), 1e-9);
        assertTrue(g.isSteady());
    }

    @Test
    public void oneJumpIsNotSteady()
    {
        Growth g = Growth.fit(new double[]{0, 1, 2, 3, 4, 5}, new double[]{100, 100, 100, 160, 100, 100});
        assertFalse(g.isSteady());
    }

    @Test
    public void flatIsNotGrowth()
    {
        Growth g = Growth.fit(new double[]{0, 1, 2}, new double[]{50, 50, 50});
        assertEquals(0, g.getMbPerHour(), 1e-9);
        assertFalse(g.isSteady());
    }

    @Test
    public void ranksBySizeUntilThereIsATrendThenByGrowth()
    {
        HeldMemoryTracker tracker = new HeldMemoryTracker();
        // "Big" holds a constant 200 MB; "Leaky" grows 6 MB per snapshot.
        for (int i = 0; i < 2; i++)
        {
            tracker.add(snapshot(i, 200, 10 + 6 * i));
        }
        assertEquals("Big", tracker.ranked().get(0).getName());

        tracker.add(snapshot(2, 200, 22));
        List<PluginHeld> top = tracker.ranked();
        assertEquals("Leaky", top.get(0).getName());
        assertEquals(36, top.get(0).getGrowth().getMbPerHour(), 1e-6);
        assertTrue(top.get(0).getGrowth().isSteady());
        assertFalse(top.get(1).getGrowth().isSteady());
    }

    @Test
    public void aLeakStartingMidSessionShowsItsFullRate()
    {
        // As in the real run: flat for four snapshots, then leaking 8 MB per 5 minutes.
        HeldMemoryTracker tracker = new HeldMemoryTracker();
        for (int i = 0; i < 10; i++)
        {
            long leaky = i < 4 ? 0 : 8 * (i - 3);
            tracker.add(new HeldSnapshot(i * FIVE_MINUTES, (300 + leaky) * MB, 100,
                    Map.of("Leaky", leaky * MB), Map.of("Leaky", 1L)));
        }
        assertEquals(96, tracker.ranked().get(0).getGrowth().getMbPerHour(), 1e-6);
        assertEquals(96, tracker.liveHeapGrowth().getMbPerHour(), 1e-6);
    }

    @Test
    public void driftOfAFewBytesIsNotGrowthAndRanksBelowBiggerHolders()
    {
        HeldMemoryTracker tracker = new HeldMemoryTracker();
        for (int i = 0; i < 3; i++)
        {
            // "Emojis" creeps up by a few hundred bytes; "Dink" holds a steady 1.2 MB.
            tracker.add(new HeldSnapshot(i * FIVE_MINUTES, 300 * MB, 100,
                    Map.of("Emojis", 5_000L + 100 * i, "Dink", 1_258_291L), Map.of("Emojis", 72L, "Dink", 40_255L)));
        }
        List<PluginHeld> top = tracker.ranked();
        assertEquals("Dink", top.get(0).getName());
        assertFalse(top.get(1).getGrowth().isGrowing());
        assertFalse(top.get(1).getGrowth().isSteady());
    }

    @Test
    public void tinyAmountsShowAsLessThanOneTenth()
    {
        assertEquals("<0.1", HeldMemoryTable.formatMb(0.004));
        assertEquals("0.0", HeldMemoryTable.formatMb(0.0));
        assertEquals("1.2", HeldMemoryTable.formatMb(1.2));
        assertEquals("", HeldMemoryTable.formatMb(null));
    }

    @Test
    public void shareOfHeapIsHeldOverLiveHeap()
    {
        HeldMemoryTracker tracker = new HeldMemoryTracker();
        tracker.add(new HeldSnapshot(0, 400 * MB, 100, Map.of("Quest Helper", 2 * MB), Map.of("Quest Helper", 1L)));
        assertEquals(0.5, tracker.ranked().get(0).getHeapPercent(), 1e-9);
        assertEquals("0.50%", HeldMemoryTable.formatPercent(0.5));
        assertEquals("<0.01%", HeldMemoryTable.formatPercent(0.001));
    }

    @Test
    public void autoDumpFiresOnceAboveTheThreshold()
    {
        AutoDumpPolicy policy = new AutoDumpPolicy();
        HeapStats below = heap(80);
        HeapStats above = heap(95);

        assertFalse(policy.shouldDump(true, 90, below));
        assertFalse(policy.shouldDump(false, 90, above));
        assertTrue(policy.shouldDump(true, 90, above));
        policy.markFired();
        assertFalse(policy.shouldDump(true, 90, above));
    }

    private static HeldSnapshot snapshot(int index, long bigMb, long leakyMb)
    {
        return new HeldSnapshot(index * TEN_MINUTES, (bigMb + leakyMb) * MB, 100,
                Map.of("Big", bigMb * MB, "Leaky", leakyMb * MB), Map.of("Big", 1000L, "Leaky", 1000L));
    }

    /** A 1,000 MB heap with this percentage still in use after the last collection. */
    private static HeapStats heap(long afterGcPercent)
    {
        long afterGc = afterGcPercent * 10 * MB;
        return new HeapStats(afterGc, 1000 * MB, 1000 * MB, Optional.of(HeapAfterGc.first(afterGc)),
                new GcPauseStats(1, 1, 1, 0), "G1");
    }
}