package com.allocprofiler;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.RuneLiteProperties;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;

@Slf4j
@PluginDescriptor(
        name = "Allocation Profiler",
        description = "Estimates heap allocation rate per plugin using JFR",
        tags = {"memory", "profiler", "developer"},
        developerPlugin = true
)
public class AllocationProfilerPlugin extends Plugin
{
    private static final double MB = 1024.0 * 1024.0;
    /** "Avg" is the plain rate over this many seconds. */
    private static final int AVG_WINDOW_SECONDS = 10;
    /**
     * Peak rates are measured over this many seconds. One second is too short:
     * a single TLAB-sized credit would read as a big spike. Being half the avg
     * window means any 10s average is the mean of two 5s windows that were
     * already checked for the peak, so peak can't fall below avg.
     */
    private static final int PEAK_WINDOW_SECONDS = 5;

    @Inject
    private PluginManager pluginManager;

    @Inject
    private ClientToolbar clientToolbar;

    private AllocationProfilerPanel panel;
    private NavigationButton navButton;
    private AllocationSampler sampler;
    private HeapMonitor heapMonitor;
    private ScheduledExecutorService ticker;

    /** Table row name -> the plugin(s) behind it, for the enabled check. */
    private final Map<String, List<Plugin>> rowPlugins = new HashMap<>();
    private final Map<String, Double> peak = new HashMap<>();

    /** Cumulative totals at each tick, oldest first, covering the avg window. */
    private record Snapshot(long nanos, Map<String, Long> totals)
    {
    }

    private final Deque<Snapshot> history = new ArrayDeque<>();
    private long sessionStartNanos;

    @Override
    protected void startUp()
    {
        panel = new AllocationProfilerPanel(this::reset);
        navButton = NavigationButton.builder()
                .tooltip("Allocation Profiler")
                .icon(icon())
                .priority(99)
                .panel(panel)
                .build();
        clientToolbar.addNavigation(navButton);

        sampler = new AllocationSampler(pluginPackages());
        sampler.start();
        heapMonitor = new HeapMonitor();
        heapMonitor.start();
        startSession();

        ticker = Executors.newSingleThreadScheduledExecutor(r ->
        {
            Thread t = new Thread(r, "alloc-profiler-tick");
            t.setDaemon(true);
            return t;
        });
        ticker.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);
    }

    @Override
    protected void shutDown()
    {
        if (ticker != null)
        {
            ticker.shutdownNow();
            ticker = null;
        }
        if (sampler != null)
        {
            sampler.close();
            sampler = null;
        }
        if (heapMonitor != null)
        {
            heapMonitor.close();
            heapMonitor = null;
        }
        clientToolbar.removeNavigation(navButton);
        peak.clear();
        history.clear();
    }

    private void startSession()
    {
        sessionStartNanos = System.nanoTime();
        history.clear();
        history.addLast(new Snapshot(sessionStartNanos, Map.of()));
    }

    /**
     * Maps every loaded plugin's package to its display name. This covers built-in
     * plugins (net.runelite.client.plugins.xyz) and Plugin Hub plugins alike.
     * Plugins sharing a package (rare) are merged under one name.
     */
    private Map<String, String> pluginPackages()
    {
        Map<String, List<Plugin>> byPackage = new HashMap<>();
        for (Plugin p : pluginManager.getPlugins())
        {
            Package pkg = p.getClass().getPackage();
            if (pkg == null || p == this)
            {
                continue;
            }
            byPackage.computeIfAbsent(pkg.getName(), k -> new ArrayList<>()).add(p);
        }

        Map<String, String> map = new HashMap<>();
        rowPlugins.clear();
        byPackage.forEach((pkg, plugins) ->
        {
            StringBuilder name = new StringBuilder();
            for (Plugin p : plugins)
            {
                PluginDescriptor d = p.getClass().getAnnotation(PluginDescriptor.class);
                if (name.length() > 0)
                {
                    name.append(" / ");
                }
                name.append(d != null ? d.name() : p.getClass().getSimpleName());
            }
            map.put(pkg, name.toString());
            rowPlugins.put(name.toString(), plugins);
        });

        // Count the profiler's own overhead separately rather than dropping it.
        map.put(getClass().getPackage().getName(), "Allocation Profiler (self)");
        return map;
    }

    /** Rows not tied to a plugin (unattributed, self) are always shown. */
    private boolean isVisible(String rowName)
    {
        List<Plugin> plugins = rowPlugins.get(rowName);
        if (plugins == null)
        {
            return true;
        }
        for (Plugin p : plugins)
        {
            if (pluginManager.isPluginEnabled(p))
            {
                return true;
            }
        }
        return false;
    }

    private int enabledPluginCount()
    {
        int n = 0;
        for (Plugin p : pluginManager.getPlugins())
        {
            if (pluginManager.isPluginEnabled(p))
            {
                n++;
            }
        }
        return n;
    }

    private synchronized void tick()
    {
        try
        {
            long now = System.nanoTime();
            Map<String, Long> totals = sampler.snapshot();
            Map<String, Long> samples = sampler.sampleCounts();

            Snapshot prev = history.peekLast();
            history.addLast(new Snapshot(now, totals));
            while (history.size() > AVG_WINDOW_SECONDS + 1)
            {
                history.removeFirst();
            }
            // Early in a session the windows are just whatever history exists.
            Snapshot avgStart = history.peekFirst();
            Snapshot peakStart = new ArrayList<>(history).get(Math.max(0, history.size() - 1 - PEAK_WINDOW_SECONDS));

            double secs = Math.max((now - prev.nanos()) / 1e9, 1e-3);
            double avgSecs = Math.max((now - avgStart.nanos()) / 1e9, 1e-3);
            double peakSecs = (now - peakStart.nanos()) / 1e9;
            double sessionSecs = Math.max((now - sessionStartNanos) / 1e9, 1e-3);

            long grandTotal = 0;
            for (long v : totals.values())
            {
                grandTotal += v;
            }

            List<AllocationProfilerPanel.Row> rows = new ArrayList<>();
            double sumNow = 0;
            double sumAvg = 0;

            for (Map.Entry<String, Long> e : totals.entrySet())
            {
                String name = e.getKey();
                long total = e.getValue();

                double avg = (total - avgStart.totals().getOrDefault(name, 0L)) / MB / avgSecs;

                // Peaks are tracked even while hidden, so a plugin that spiked and
                // was then switched off still shows its peak when switched back on.
                // Including avg covers the first seconds, before a full 5s window
                // exists, so peak is never below avg.
                double windowRate = peakSecs >= 1
                        ? (total - peakStart.totals().getOrDefault(name, 0L)) / MB / peakSecs
                        : 0;
                peak.merge(name, Math.max(windowRate, avg), Math::max);

                if (!isVisible(name))
                {
                    continue;
                }

                double rate = (total - prev.totals().getOrDefault(name, 0L)) / MB / secs;
                sumNow += rate;
                sumAvg += avg;

                rows.add(new AllocationProfilerPanel.Row(
                        name,
                        rate,
                        avg,
                        peak.getOrDefault(name, 0.0),
                        total / MB / sessionSecs,
                        total / MB,
                        grandTotal > 0 ? 100.0 * total / grandTotal : 0,
                        samples.getOrDefault(name, 0L)));
            }

            HeapMonitor.Stats heap = heapMonitor.snapshot();
            String summary = summary(heap, sessionSecs, grandTotal / MB, sumNow, sumAvg);
            Map<String, String> meta = metadata(heap, sessionSecs, grandTotal / MB);

            SwingUtilities.invokeLater(() -> panel.update(rows, summary, meta));
        }
        catch (Exception ex)
        {
            log.warn("Allocation profiler tick failed", ex);
        }
    }

    /** The block of text at the top of the panel: short lines that fit the sidebar. */
    private static String summary(HeapMonitor.Stats h, double sessionSecs, double totalMb, double nowMbs, double avgMbs)
    {
        StringBuilder sb = new StringBuilder();
        sb.append("Session ").append(duration(sessionSecs));
        sb.append(String.format(Locale.ROOT, "%nAllocated %,.0f MB · %.1f MB/s", totalMb, totalMb / sessionSecs));
        sb.append(String.format(Locale.ROOT, "%nRate now %.1f · 10s avg %.1f MB/s", nowMbs, avgMbs));
        sb.append(String.format(Locale.ROOT, "%nHeap %,d / %,d MB (%.0f%%)",
                h.heapUsed() >> 20, h.heapMax() >> 20, 100.0 * h.heapUsed() / h.heapMax()));
        if (h.afterGcLast() >= 0)
        {
            sb.append(String.format(Locale.ROOT, "%nAfter GC %,d MB (low %,d · high %,d)",
                    h.afterGcLast() >> 20, h.afterGcLow() >> 20, h.afterGcHigh() >> 20));
        }
        else
        {
            sb.append("\nAfter GC: none yet");
        }
        sb.append(String.format(Locale.ROOT, "%nGC pauses %,d · %,d ms · max %,d ms",
                h.pauses(), h.pauseMsTotal(), h.pauseMsMax()));
        sb.append(String.format(Locale.ROOT, "%nGC time %.1f%% of last minute", h.pausePctRecent()));
        return sb.toString();
    }

    /** Key/value lines written at the top of an exported CSV. */
    private Map<String, String> metadata(HeapMonitor.Stats h, double sessionSecs, double totalMb)
    {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("captured_at", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        m.put("runelite_version", RuneLiteProperties.getVersion());
        m.put("java_version", System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        m.put("os", System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        m.put("cpu_cores", String.valueOf(Runtime.getRuntime().availableProcessors()));
        m.put("garbage_collector", h.collectors());
        m.put("plugins_enabled", String.valueOf(enabledPluginCount()));
        m.put("session_seconds", String.format(Locale.ROOT, "%.0f", sessionSecs));
        m.put("allocated_total_mb", String.format(Locale.ROOT, "%.1f", totalMb));
        m.put("allocated_avg_mb_per_s", String.format(Locale.ROOT, "%.2f", totalMb / sessionSecs));
        m.put("heap_used_mb", String.valueOf(h.heapUsed() >> 20));
        m.put("heap_committed_mb", String.valueOf(h.heapCommitted() >> 20));
        m.put("heap_max_mb", String.valueOf(h.heapMax() >> 20));
        m.put("heap_after_gc_last_mb", h.afterGcLast() < 0 ? "" : String.valueOf(h.afterGcLast() >> 20));
        m.put("heap_after_gc_low_mb", h.afterGcLow() < 0 ? "" : String.valueOf(h.afterGcLow() >> 20));
        m.put("heap_after_gc_high_mb", h.afterGcHigh() < 0 ? "" : String.valueOf(h.afterGcHigh() >> 20));
        m.put("gc_pauses", String.valueOf(h.pauses()));
        m.put("gc_pause_total_ms", String.valueOf(h.pauseMsTotal()));
        m.put("gc_pause_longest_ms", String.valueOf(h.pauseMsMax()));
        m.put("gc_pause_pct_last_minute", String.format(Locale.ROOT, "%.2f", h.pausePctRecent()));
        return m;
    }

    private static String duration(double secs)
    {
        long s = (long) secs;
        if (s >= 3600)
        {
            return String.format(Locale.ROOT, "%dh %02dm", s / 3600, (s % 3600) / 60);
        }
        return String.format(Locale.ROOT, "%dm %02ds", s / 60, s % 60);
    }

    private synchronized void reset()
    {
        if (sampler != null)
        {
            sampler.reset();
        }
        if (heapMonitor != null)
        {
            heapMonitor.reset();
        }
        peak.clear();
        startSession();
    }

    private static BufferedImage icon()
    {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x4CAF50));
        g.fillRect(2, 9, 3, 6);
        g.fillRect(7, 5, 3, 10);
        g.fillRect(12, 1, 3, 14);
        g.dispose();
        return img;
    }
}