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
package com.memoryinspector.memory.heap;

import com.memoryinspector.common.jvm.HeapMonitor;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.zip.GZIPOutputStream;

public final class HeapDumper
{
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
	private static final double SPACE_MARGIN = 1.2;
	private static final double COMPRESSED_RATIO = 0.35;

	private final Path folder;

	public HeapDumper(Path folder)
	{
		this.folder = folder;
	}

	public Path folder()
	{
		return folder;
	}

	public static long estimatedBytes(boolean compress)
	{
		return (long) (HeapMonitor.usedNow() * (compress ? COMPRESSED_RATIO : 1.0));
	}

	public HeapDump dump(boolean compress, boolean automatic) throws IOException
	{
		Files.createDirectories(folder);
		// While compressing, the plain dump and the compressed one exist together.
		long needed = (long) (HeapMonitor.usedNow() * (compress ? 1 + COMPRESSED_RATIO : 1) * SPACE_MARGIN);
		long free = Files.getFileStore(folder).getUsableSpace();
		if (free < needed)
		{
			throw new IOException(String.format(Locale.ROOT,
				"not enough disk space: needs about %,d MB, %,d MB free", needed >> 20, free >> 20));
		}

		Path file = freeName("heap-" + LocalDateTime.now().format(STAMP));
		long start = System.nanoTime();
		ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpHeap(file.toString(), true);
		long pauseMillis = (System.nanoTime() - start) / 1_000_000;
		if (compress)
		{
			file = gzip(file);
		}
		return new HeapDump(file, Files.size(file), pauseMillis, automatic);
	}

	private Path freeName(String base)
	{
		Path file = folder.resolve(base + ".hprof");
		for (int n = 2; Files.exists(file) || Files.exists(file.resolveSibling(file.getFileName() + ".gz")); n++)
		{
			file = folder.resolve(base + "-" + n + ".hprof");
		}
		return file;
	}

	private static Path gzip(Path file) throws IOException
	{
		Path gz = file.resolveSibling(file.getFileName() + ".gz");
		try (InputStream in = Files.newInputStream(file);
			OutputStream out = new GZIPOutputStream(Files.newOutputStream(gz), 1 << 16))
		{
			in.transferTo(out);
		}
		Files.delete(file);
		return gz;
	}
}
