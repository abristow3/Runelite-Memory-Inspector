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
package com.memoryinspector.memory.ui;

import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.common.util.ByteUnits;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.StringJoiner;

final class MemorySummaryFormatter
{
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

	private MemorySummaryFormatter()
	{
	}

	static String format(MemoryReport r)
	{
		StringJoiner lines = new StringJoiner("\n");
		lines.add(heapLine(r));
		double unattributed = r.unattributedGrowth();
		if (unattributed >= MemoryReport.MIN_UNATTRIBUTED_MB_PER_HOUR)
		{
			lines.add(f("%.0f MB/hour of that growth isn't in any plugin's own objects · Dump heap to see what it is",
					unattributed));
		}

		if (r.getLatest() != null)
		{
			lines.add(pluginsLine(r.getLatest()));
		}
		lines.add(f("Snapshot interval: %d s", r.getSnapshotIntervalSeconds()));
		lines.add(f("Trend window: %d min", r.getTrendWindowMinutes()));
		lines.add(snapshotLine(r));
		if (!r.getDumpStatus().isEmpty())
		{
			lines.add(r.getDumpStatus());
		}
		return lines.toString();
	}

	private static String heapLine(MemoryReport r)
	{
		HeldSnapshot latest = r.getLatest();
		if (latest == null)
		{
			return "Live heap: waiting for the first snapshot";
		}
		String line = f("Live heap %,d MB of %,d MB", ByteUnits.toWholeMb(latest.getLiveHeapBytes()),
			ByteUnits.toWholeMb(r.getHeap().limitBytes()));
		if (!r.hasTrend())
		{
			return line;
		}
		double growth = r.getLiveHeapGrowth().getMbPerHour();
		if (!r.getLiveHeapGrowth().isGrowing())
		{
			return line + " · not growing";
		}
		double hours = r.hoursUntilFull();
		return line + f(" · growing %.0f MB/hour · full in about %s at this rate", growth, duration(hours));
	}

	private static String pluginsLine(HeldSnapshot s)
	{
		double percent = s.getLiveHeapBytes() > 0 ? 100.0 * s.pluginBytes() / s.getLiveHeapBytes() : 0;
		return f("Plugins' own objects: %.1f MB, %.1f%% of the live heap", ByteUnits.toMb(s.pluginBytes()), percent);
	}

	private static String snapshotLine(MemoryReport r)
	{
		String next = "next at " + CLOCK.format(Instant.ofEpochMilli(r.getNextSnapshotAtMillis()));
		String progress = r.hasTrend()
			? f("%d snapshots", r.getSnapshots())
			: f("%d of %d snapshots needed for trends", r.getSnapshots(), Growth.MIN_POINTS);
		HeldSnapshot latest = r.getLatest();
		String pause = latest == null ? "" : f(" · last one paused the client %.1f s (about %d frames)",
				latest.getPauseMillis() / 1000.0, r.getDroppedFrames());

		return progress + " · " + next + pause;
	}

	private static String duration(double hours)
	{
		if (hours < 1)
		{
			return f("%.0f min", Math.max(1, hours * 60));
		}
		return hours < 48 ? f("%.0f h", hours) : f("%.0f days", hours / 24);
	}

	private static String f(String format, Object... args)
	{
		return String.format(Locale.ROOT, format, args);
	}
}
