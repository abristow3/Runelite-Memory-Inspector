package com.allocprofiler.memory;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Appends snapshots to one CSV file over time. The first write adds the
 * session details as {@code # key,value} lines and a header; every write
 * after that adds one row per plugin, prefixed with the time and the
 * client's total. The file is reopened for each write, so it stays complete
 * if the client crashes.
 */
final class CsvLog
{
	private static final String PREFIX_HEADER = "log_seconds,session_seconds,client_total_mb,plugins_enabled,"
			+ "heap_used_mb,heap_after_gc_mb,gc_pauses,gc_pause_total_ms,";

	private final Path file;
	private final long startNanos = System.nanoTime();
	private boolean headerWritten;

	CsvLog(Path file)
	{
		this.file = file;
	}

	Path file()
	{
		return file;
	}

	void append(AllocationReport s) throws IOException
	{
		Files.createDirectories(file.getParent());
		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8,
				StandardOpenOption.CREATE, StandardOpenOption.APPEND)))
		{
			if (!headerWritten)
			{
				SessionMetadata.describe(s, LocalDateTime.now())
						.forEach((key, value) -> out.println("# " + key + "," + CsvExporter.quote(value)));
				out.println(PREFIX_HEADER + CsvExporter.HEADER);
				headerWritten = true;
			}
			HeapStats heap = s.getHeap();
			String afterGc = heap.getAfterGc().map(a -> String.valueOf(ByteUnits.toWholeMb(a.getLastBytes()))).orElse("");
			String prefix = String.format(Locale.ROOT, "%.1f,%.1f,%.3f,%d,%d,%s,%d,%d,",
					(System.nanoTime() - startNanos) / 1e9, s.getSessionSeconds(), s.allocatedMb(), s.getEnabledPlugins(),
					ByteUnits.toWholeMb(heap.getUsedBytes()), afterGc, heap.getPauses().getCount(), heap.getPauses().getTotalMs());
			s.getPlugins().forEach(row -> out.println(prefix + CsvExporter.line(row)));
			if (out.checkError())
			{
				throw new IOException("Write failed: " + file);
			}
		}
	}
}
