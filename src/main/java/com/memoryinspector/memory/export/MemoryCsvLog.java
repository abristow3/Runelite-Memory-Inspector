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
package com.memoryinspector.memory.export;

import com.memoryinspector.common.util.ByteUnits;
import com.memoryinspector.common.util.Csv;
import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.memory.model.PluginHeld;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;

/**
 * Appends one row per plugin for each memory snapshot, after the run details. Example:
 *
 * # snapshot_interval_s,30
 * # trend_window_min, 15
 * # java_version,17.0.13
 * # java_vendor,Eclipse Adoptium
 * # max_heap_mb,8192
 * # jvm_uptime_min,2
 * # enabled_plugins,63
 * taken_at_ms,live_heap_mb,pause_ms,plugin,held_mb,objects,heap_pct,growth_mb_per_h,growing,steady,dropped_frames
 * 1796598023675,379.4,116,Leaky Test Plugin,14.600,106002,3.8482,98.85,true,true,7
 * 1796598023675,379.4,116,Quest Helper,2.000,63318,0.5271,0.12,false,false,7
 * 1796598023675,379.4,116,Dink,1.200,40255,0.3163,0.00,false,false,7
 */
public final class MemoryCsvLog
{
	private static final String HEADER = "taken_at_ms,live_heap_mb,pause_ms,plugin,held_mb,objects,heap_pct,"
			+ "growth_mb_per_h,growing,steady,dropped_frames";
	private final Path file;
	private boolean headerWritten;
	private long lastLoggedMillis = -1;
	private final Map<String, String> details;

	public MemoryCsvLog(Path file, Map<String, String> details)
	{
		this.file = file;
		this.details = details;
	}

	public void append(MemoryReport report) throws IOException
	{
		HeldSnapshot s = report.getLatest();
		if (s == null || s.getTakenAtMillis() == lastLoggedMillis)
		{
			return;
		}

		Files.createDirectories(file.getParent());

		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8,
			StandardOpenOption.CREATE, StandardOpenOption.APPEND)))
		{
			if (!headerWritten)
			{
				details.forEach((key, value) -> out.println("# " + key + "," + Csv.quote(value)));
				out.println(HEADER);
				headerWritten = true;
			}
			for (PluginHeld row : report.getRows())
			{
				Growth g = row.getGrowth();
				out.println(String.format(Locale.ROOT, "%d,%.1f,%d,%s,%.3f,%d,%.4f,%.2f,%b,%b,%d",
						s.getTakenAtMillis(), ByteUnits.toMb(s.getLiveHeapBytes()), s.getPauseMillis(),
						Csv.quote(row.getName()), row.getHeldMb(), row.getObjects(), row.getHeapPercent(),
						g.getMbPerHour(), g.isGrowing(), g.isSteady(), report.getDroppedFrames()));
			}
			if (out.checkError())
			{
				throw new IOException("Write failed: " + file);
			}
		}
		lastLoggedMillis = s.getTakenAtMillis();
	}
}
