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

import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.common.util.ByteUnits;
import com.memoryinspector.common.util.Csv;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

public final class MemoryCsvLog
{
	private static final String HEADER = "taken_at_ms,live_heap_mb,pause_ms,plugin,held_mb,objects,heap_pct";

	private final Path file;
	private boolean headerWritten;
	private long lastLoggedMillis = -1;

	public MemoryCsvLog(Path file)
	{
		this.file = file;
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
				out.println(HEADER);
				headerWritten = true;
			}
			for (String owner : s.getBytesByOwner().keySet())
			{
				out.println(String.format(Locale.ROOT, "%d,%.1f,%d,%s,%.3f,%d,%.4f", s.getTakenAtMillis(),
					ByteUnits.toMb(s.getLiveHeapBytes()), s.getPauseMillis(), Csv.quote(owner),
					ByteUnits.toMb(s.bytes(owner)), s.objects(owner), s.heapPercent(owner)));
			}
			if (out.checkError())
			{
				throw new IOException("Write failed: " + file);
			}
		}
		lastLoggedMillis = s.getTakenAtMillis();
	}
}
