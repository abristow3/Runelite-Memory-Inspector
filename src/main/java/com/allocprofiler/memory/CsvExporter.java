package com.allocprofiler.memory;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Writes a snapshot as CSV: session details as {@code # key,value} lines, then
 * one row per plugin, biggest total first. Low-confidence rows are included
 * and flagged rather than dropped.
 */
final class CsvExporter
{
    static final String HEADER = "plugin,now_5s_mb_per_s,avg_20s_mb_per_s,peak_5s_mb_per_s,"
            + "session_avg_mb_per_s,total_mb,share_pct,samples,low_confidence,error_typical_pct,error_max_pct";

    private CsvExporter()
    {
    }

    static void write(Path file, List<PluginRates> rows, Map<String, String> metadata) throws IOException
    {
        List<PluginRates> sorted = rows.stream()
                .sorted(Comparator.comparingDouble(PluginRates::getTotalMb).reversed())
                .collect(Collectors.toList());

        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8)))
        {
            // Spreadsheets show these as rows above the table; pandas skips them with comment='#'.
            metadata.forEach((key, value) -> out.println("# " + key + "," + quote(value)));
            out.println(HEADER);
            sorted.forEach(row -> out.println(line(row)));
            if (out.checkError())
            {
                throw new IOException("Write failed: " + file);
            }
        }
    }

    static String line(PluginRates r)
    {
        return String.format(Locale.ROOT, "%s,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%d,%b,%s,%s",
                quote(r.getName()), r.getNowMbs(), r.getAvgMbs(), r.getPeakMbs(), r.getSessionMbs(),
                r.getTotalMb(), r.getSharePct(), r.getSamples(), r.isLowConfidence(),
                percent(r.typicalErrorPct()), percent(r.worstErrorPct()));
    }

    /** One decimal place; blank when there are no samples to estimate from. */
    private static String percent(double value)
    {
        return Double.isInfinite(value) ? "" : String.format(Locale.ROOT, "%.1f", value);
    }

    /** Quotes a field when it contains a comma, quote or line break. */
    static String quote(String s)
    {
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r"))
        {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}