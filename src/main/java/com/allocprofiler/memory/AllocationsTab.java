package com.allocprofiler.memory;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * The inspector's second tab: how much garbage each plugin creates, which
 * drives garbage collection and the stutter it causes.
 */
final class AllocationsTab extends JPanel
{
    private static final int FEW = PluginRates.LOW_CONFIDENCE_SAMPLES;
    private static final String LEGEND = "Avg: last 20s. Peak: highest 5s rate since reset. Figures update every 5 seconds. "
            + "Share: % of all allocation since reset. Grey rows have under " + FEW
            + " samples, too few to trust. Hover a row for more, including its likely error. "
            + "Totals are exact per thread; how a shared thread splits between plugins is estimated. "
            + "Figures show allocation, not memory held.";

    private final AllocationTableModel model = new AllocationTableModel();
    private final AllocationTable table = new AllocationTable(model);
    private final JTextArea status = TextAreas.plain("Waiting for data…");
    private AllocationReport latest;

    AllocationsTab()
    {
        super(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        JCheckBox hideFew = new JCheckBox("Hide rows under " + FEW + " samples");
        hideFew.addActionListener(e -> table.setHideLowConfidence(hideFew.isSelected()));
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.add(status, BorderLayout.CENTER);
        top.add(hideFew, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(TextAreas.wrapping(LEGEND), BorderLayout.SOUTH);
    }

    void display(AllocationReport report)
    {
        latest = report;
        model.setRows(report.getPlugins());
        status.setText(SummaryFormatter.format(report));
    }

    void showError(String message)
    {
        status.setText(message);
    }

    /** The latest report, for exporting; null before the first. */
    AllocationReport latest()
    {
        return latest;
    }
}