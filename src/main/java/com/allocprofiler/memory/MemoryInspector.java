package com.allocprofiler.memory;

import com.allocprofiler.AllocationProfilerConfig;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.RuneLite;
import net.runelite.client.plugins.PluginManager;

/**
 * A window showing which plugins hold growing amounts of memory (Memory tab)
 * and which allocate the most (Allocations tab). Like the developer tools'
 * other inspectors, it only measures while open: opening starts tracking,
 * closing stops it and releases everything. Use on the Swing EDT.
 */
@Slf4j
@Singleton
public class MemoryInspector extends JFrame
{
    private static final Path OUTPUT_FOLDER = RuneLite.RUNELITE_DIR.toPath().resolve("allocation-profiler");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final int LOG_SECONDS = 10;

    private final PluginManager pluginManager;
    private final AllocationProfilerConfig config;
    /** Kept across openings, so the automatic dump fires at most once per client run. */
    private final AutoDumpPolicy autoDump = new AutoDumpPolicy();
    private final HeapDumper dumper = new HeapDumper(OUTPUT_FOLDER);
    private final MemoryTab memoryTab = new MemoryTab();
    private final AllocationsTab allocationsTab = new AllocationsTab();
    private final JCheckBox logCsv = new JCheckBox("Log CSV every " + LOG_SECONDS + "s");

    private HeapMonitor heapMonitor;
    private AllocationProfiler allocation;
    private MemoryProfiler memory;
    private CsvLog allocationLog;
    private MemoryCsvLog memoryLog;
    private long lastLogNanos;

    @Inject
    public MemoryInspector(PluginManager pluginManager, AllocationProfilerConfig config)
    {
        this.pluginManager = pluginManager;
        this.config = config;

        setTitle("RuneLite Memory Inspector");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter()
        {
            @Override
            public void windowClosing(WindowEvent e)
            {
                close();
            }
        });

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Memory", memoryTab);
        tabs.addTab("Allocations", allocationsTab);

        setLayout(new BorderLayout());
        add(buildToolbar(), BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        setPreferredSize(new Dimension(760, 600));
        pack();
    }

    public void toggle()
    {
        if (isVisible())
        {
            close();
        }
        else
        {
            open();
        }
    }

    public void open()
    {
        if (memory == null)
        {
            start();
        }
        setVisible(true);
        toFront();
    }

    public void close()
    {
        stop();
        setVisible(false);
    }

    private JPanel buildToolbar()
    {
        JButton reset = new JButton("Reset");
        reset.addActionListener(e -> reset());
        JButton export = new JButton("Export CSV");
        export.addActionListener(new ExportCsvAction(this, allocationsTab::latest));
        JButton dump = new JButton("Dump heap");
        dump.addActionListener(new DumpHeapAction(this, () -> memory, config, dumper));
        logCsv.addActionListener(e -> toggleLogging());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(reset);
        toolbar.add(export);
        toolbar.add(dump);
        toolbar.add(logCsv);
        return toolbar;
    }

    private void start()
    {
        PluginCatalog catalog = new PluginCatalog(pluginManager);
        heapMonitor = new HeapMonitor();
        heapMonitor.start();
        allocation = new AllocationProfiler(catalog, heapMonitor, r -> SwingUtilities.invokeLater(() -> show(r)));
        memory = new MemoryProfiler(catalog.owners(), heapMonitor, config, dumper, autoDump,
                r -> SwingUtilities.invokeLater(() -> show(r)));
        try
        {
            allocation.start();
        }
        catch (IOException ex)
        {
            log.warn("Could not start allocation tracking", ex);
            allocationsTab.showError("Allocation tracking could not start: " + ex.getMessage());
        }
        memory.start();
    }

    private void stop()
    {
        if (memory == null)
        {
            return;
        }
        memory.close();
        allocation.close();
        heapMonitor.close();
        memory = null;
        allocation = null;
        heapMonitor = null;
        logCsv.setSelected(false);
        toggleLogging();
    }

    private void reset()
    {
        if (memory != null)
        {
            heapMonitor.reset();
            allocation.reset();
            memory.reset();
        }
    }

    private void show(AllocationReport report)
    {
        // Reports still queued when the window closed are dropped.
        if (allocation == null)
        {
            return;
        }
        allocationsTab.display(report);
        long now = System.nanoTime();
        if (allocationLog != null && now - lastLogNanos >= LOG_SECONDS * 1_000_000_000L)
        {
            lastLogNanos = now;
            try
            {
                allocationLog.append(report);
            }
            catch (IOException ex)
            {
                loggingFailed(ex);
            }
        }
    }

    private void show(MemoryReport report)
    {
        if (memory == null)
        {
            return;
        }
        memoryTab.display(report);
        if (memoryLog != null)
        {
            try
            {
                memoryLog.append(report);
            }
            catch (IOException ex)
            {
                loggingFailed(ex);
            }
        }
    }

    private void toggleLogging()
    {
        if (!logCsv.isSelected())
        {
            allocationLog = null;
            memoryLog = null;
            return;
        }
        String stamp = LocalDateTime.now().format(STAMP);
        allocationLog = new CsvLog(OUTPUT_FOLDER.resolve("allocation-log-" + stamp + ".csv"));
        memoryLog = new MemoryCsvLog(OUTPUT_FOLDER.resolve("memory-log-" + stamp + ".csv"));
        lastLogNanos = 0;
        logCsv.setToolTipText("Writing to " + OUTPUT_FOLDER);
    }

    private void loggingFailed(IOException ex)
    {
        logCsv.setSelected(false);
        toggleLogging();
        JOptionPane.showMessageDialog(this, "Could not write log:\n" + ex.getMessage(), "Logging stopped",
                JOptionPane.ERROR_MESSAGE);
    }
}