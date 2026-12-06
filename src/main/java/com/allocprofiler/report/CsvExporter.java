package com.allocprofiler.report;

import com.allocprofiler.rates.PluginRates;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CsvExporter
{
    static final String HEADER = "plugin,now_1s_mb_per_s,avg_10s_mb_per_s,peak_5s_mb_per_s,"
            + "session_avg_mb_per_s,total_mb,share_pct,samples,low_confidence";

    private CsvExporter()
    {
    }

    public static void write(Path file, List<PluginRates> rows, Map<String, String> metadata) throws IOException
    {
        List<PluginRates> sorted = rows.stream()
                .sorted(Comparator.comparingDouble(PluginRates::totalMb).reversed())
                .toList();

        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8)))
        {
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
        return String.format(Locale.ROOT, "%s,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%d,%b",
                quote(r.name()), r.nowMbs(), r.avgMbs(), r.peakMbs(), r.sessionMbs(),
                r.totalMb(), r.sharePct(), r.samples(), r.isLowConfidence());
    }

    static String quote(String s)
    {
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r"))
        {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
