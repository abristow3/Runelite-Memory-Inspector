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

import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.PluginHeld;
import com.memoryinspector.common.util.ByteUnits;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.function.IntSupplier;
import java.util.function.ToLongFunction;

public final class HeldMemoryTracker
{
	// Matches the largest trend window the config allows.
	private static final long HISTORY_MILLIS = 60 * 60_000L;
	private static final double MS_PER_HOUR = 3_600_000.0;

	private final Deque<HeldSnapshot> history = new ArrayDeque<>();
	private final IntSupplier windowMinutes;

	public HeldMemoryTracker(IntSupplier windowMinutes)
	{
		this.windowMinutes = windowMinutes;
	}

	void add(HeldSnapshot snapshot)
	{
		history.addLast(snapshot);
		while (history.peekFirst().getTakenAtMillis() < snapshot.getTakenAtMillis() - HISTORY_MILLIS)
		{
			history.removeFirst();
		}
	}

	void clear()
	{
		history.clear();
	}

	int size()
	{
		return history.size();
	}

	Optional<HeldSnapshot> latest()
	{
		return Optional.ofNullable(history.peekLast());
	}

	Growth liveHeapGrowth()
	{
		return fit(HeldSnapshot::getLiveHeapBytes);
	}

	List<PluginHeld> ranked()
	{
		HeldSnapshot latest = history.peekLast();
		if (latest == null)
		{
			return List.of();
		}
		List<PluginHeld> rows = new ArrayList<>();
		for (String owner : latest.getBytesByOwner().keySet())
		{
			rows.add(new PluginHeld(owner, ByteUnits.toMb(latest.bytes(owner)), latest.heapPercent(owner),
				latest.objects(owner), fit(s -> s.bytes(owner))));
		}
		Comparator<PluginHeld> bySize = Comparator.comparingDouble(PluginHeld::getHeldMb);
		Comparator<PluginHeld> steady = Comparator.comparing((PluginHeld r) -> r.getGrowth().isSteady());
		Comparator<PluginHeld> growing = Comparator.comparing((PluginHeld r) -> r.getGrowth().isGrowing());
		Comparator<PluginHeld> byGrowth = Comparator.comparingDouble((PluginHeld r) ->
			r.getGrowth().isGrowing() ? r.getGrowth().getMbPerHour() : 0);
		rows.sort(steady.thenComparing(growing).thenComparing(byGrowth).thenComparing(bySize).reversed());
		return List.copyOf(rows);
	}

	private Growth fit(ToLongFunction<HeldSnapshot> bytes)
	{
		List<HeldSnapshot> recent = recent();
		if (recent.isEmpty())
		{
			return Growth.none();
		}
		HeldSnapshot first = recent.get(0);
		double[] hours = new double[recent.size()];
		double[] mb = new double[recent.size()];
		int i = 0;
		for (HeldSnapshot s : recent)
		{
			hours[i] = (s.getTakenAtMillis() - first.getTakenAtMillis()) / MS_PER_HOUR;
			mb[i] = ByteUnits.toMb(bytes.applyAsLong(s));
			i++;
		}
		return Growth.fit(hours, mb);
	}

	private List<HeldSnapshot> recent()
	{
		HeldSnapshot latest = history.peekLast();
		if (latest == null)
		{
			return List.of();
		}
		long cutoff = latest.getTakenAtMillis() - windowMinutes.getAsInt() * 60_000L;
		List<HeldSnapshot> recent = new ArrayList<>();
		for (HeldSnapshot s : history)
		{
			if (s.getTakenAtMillis() >= cutoff)
			{
				recent.add(s);
			}
		}
		return recent;
	}
}
