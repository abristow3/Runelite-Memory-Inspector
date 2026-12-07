package com.allocprofiler.memory;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

/**
 * Appends each held-memory snapshot to its own CSV file: one row per plugin
 * holding memory, with the live heap and the snapshot's pause. Reopened for
 * each write, so it stays complete if the client crashes.
 */
final class MemoryCsvLog
{
    static final String HEADER = "taken_at_ms,live_heap_mb,pause_ms,plugin,held_mb,objects,heap_pct";

    private final Path file;
    private boolean headerWritten;
    private long lastLoggedMillis = -1;

    MemoryCsvLog(Path file)
    {
        this.file = file;
    }

    /** Writes the report's latest snapshot, unless it was already written. */
    void append(MemoryReport report) throws IOException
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
                        ByteUnits.toMb(s.getLiveHeapBytes()), s.getPauseMillis(), CsvExporter.quote(owner),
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