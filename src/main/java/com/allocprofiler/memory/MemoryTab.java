package com.allocprofiler.memory;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * The inspector's first tab: is the client heading for an out-of-memory
 * crash, and which plugins are steadily holding more memory.
 */
final class MemoryTab extends JPanel
{
    private static final String LEGEND = "Held MB counts each plugin's own objects after a full garbage collection, "
            + "so it is a lower bound: strings, arrays and collections a plugin holds count under Java's own classes. "
            + "Growth is a straight-line trend over the last " + HeldMemoryTracker.TREND_SNAPSHOTS + " snapshots; under "
            + (int) Growth.MIN_GROWTH_MB_PER_HOUR + " MB/hour counts as not growing. \"Steady\" means the growth fits a line "
            + "well, which points to a leak more than a one-off jump does. Each snapshot pauses the client briefly. For the full picture, "
            + "use Dump heap and open the file in Eclipse Memory Analyzer.";

    private final HeldMemoryTableModel model = new HeldMemoryTableModel();
    private final JTextArea summary = TextAreas.plain("Waiting for the first snapshot…");

    MemoryTab()
    {
        super(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        add(summary, BorderLayout.NORTH);
        add(new JScrollPane(new HeldMemoryTable(model)), BorderLayout.CENTER);
        add(TextAreas.wrapping(LEGEND), BorderLayout.SOUTH);
    }

    void display(MemoryReport report)
    {
        model.setRows(report.getRows());
        summary.setText(MemorySummaryFormatter.format(report));
    }
}