/*
 * Copyright (c) 2026, Alex Bristow <https://github.com/abristow3>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.memoryinspector.memory.tracking;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.PluginHeld;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class HeldMemoryTrackerTest
{
	private static final long MB = 1 << 20;
	private static final long TEN_MINUTES = 600_000;
	private static final long FIVE_MINUTES = 300_000;
	private static final long THIRTY_SECONDS = 30_000;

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
		HeldMemoryTracker tracker = new HeldMemoryTracker(() -> 25);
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
	public void steadyGrowthRanksAboveAOneOffJump()
	{
		HeldMemoryTracker tracker = new HeldMemoryTracker(() -> 25);
		long[] steadyMb = {0, 1, 2, 3, 4, 5};
		long[] jumpyMb = {0, 0, 0, 0, 0, 50};
		for (int i = 0; i < steadyMb.length; i++)
		{
			tracker.add(new HeldSnapshot(i * FIVE_MINUTES, 500 * MB, 100,
					Map.of("Steady", steadyMb[i] * MB, "Jumpy", jumpyMb[i] * MB), Map.of("Steady", 1L, "Jumpy", 1L)));
		}

		List<PluginHeld> rows = tracker.ranked();

		assertEquals("Steady", rows.get(0).getName());
		assertTrue(rows.get(0).getGrowth().isSteady());
		assertTrue(rows.get(1).getGrowth().isGrowing());
		assertFalse(rows.get(1).getGrowth().isSteady());
		assertTrue(rows.get(1).getGrowth().getMbPerHour() > rows.get(0).getGrowth().getMbPerHour());
	}

	@Test
	public void aLeakStartingMidSessionShowsItsFullRate()
	{
		// As in the real run: flat for four snapshots, then leaking 8 MB per 5 minutes.
		HeldMemoryTracker tracker = new HeldMemoryTracker(() -> 25);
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
		HeldMemoryTracker tracker = new HeldMemoryTracker(() -> 25);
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
	public void snapshotsOlderThanTheWindowAreIgnored()
	{
		// Leaks for the first 20 minutes, then holds steady for 20 minutes.
		HeldMemoryTracker tracker = new HeldMemoryTracker(() -> 15);
		for (int i = 0; i <= 80; i++)
		{
			long mb = Math.min(i, 40);
			tracker.add(new HeldSnapshot(i * THIRTY_SECONDS, (300 + mb) * MB, 100,
					Map.of("Leaky", mb * MB), Map.of("Leaky", 1L)));
		}
		assertFalse(tracker.ranked().get(0).getGrowth().isGrowing());
	}

	@Test
	public void shareOfHeapIsHeldOverLiveHeap()
	{
		HeldMemoryTracker tracker = new HeldMemoryTracker(() -> 25);
		tracker.add(new HeldSnapshot(0, 400 * MB, 100, Map.of("Quest Helper", 2 * MB), Map.of("Quest Helper", 1L)));
		assertEquals(0.5, tracker.ranked().get(0).getHeapPercent(), 1e-9);
	}

	private static HeldSnapshot snapshot(int index, long bigMb, long leakyMb)
	{
		return new HeldSnapshot(index * TEN_MINUTES, (bigMb + leakyMb) * MB, 100,
			Map.of("Big", bigMb * MB, "Leaky", leakyMb * MB), Map.of("Big", 1000L, "Leaky", 1000L));
	}
}
