package com.allocprofiler;

import com.allocprofiler.rates.PluginRates;
import com.allocprofiler.report.ProfilerSnapshot;
import com.allocprofiler.report.SummaryFormatter;
import com.allocprofiler.ui.AllocationTable;
import com.allocprofiler.ui.AllocationTableModel;
import com.allocprofiler.ui.ExportCsvAction;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.image.BufferedImage;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.PluginPanel;


final class AllocationProfilerPanel extends PluginPanel
{
    private static final int FEW = PluginRates.LOW_CONFIDENCE_SAMPLES;
    private static final String LEGEND = "Avg: last 10s. Peak: highest 5s rate since reset. "
            + "Share: % of all allocation since reset. Grey rows have under " + FEW
            + " samples, too few to trust. Hover a row for more.\n\n"
            + "\"After GC\" creeping upward over a long session can mean a leak. "
            + "Long GC pauses are felt as stutter. Allocation figures are estimates, not memory held.";

    private final AllocationTableModel model = new AllocationTableModel();
    private final AllocationTable table = new AllocationTable(model);
    private final JTextArea status = wrappingText("Waiting for data…");
    private ProfilerSnapshot latest;

    AllocationProfilerPanel(Runnable onReset)
    {
        super(false);
        setLayout(new BorderLayout(0, 6));
        setBorder(new EmptyBorder(8, 8, 8, 8));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(PANEL_WIDTH, 500));

        add(buildHeader(onReset), BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(wrappingText(LEGEND), BorderLayout.SOUTH);
    }

    void display(ProfilerSnapshot snapshot)
    {
        latest = snapshot;
        model.setRows(snapshot.plugins());
        status.setText(SummaryFormatter.format(snapshot));
    }

    static BufferedImage icon()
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

    private JPanel buildHeader(Runnable onReset)
    {
        JLabel title = new JLabel("Allocation Profiler");
        title.setFont(title.getFont().deriveFont(Font.BOLD));

        JButton reset = new JButton("Reset");
        reset.addActionListener(e -> onReset.run());
        JButton export = new JButton("Export CSV");
        export.addActionListener(new ExportCsvAction(this, () -> latest));
        JPanel buttons = new JPanel(new GridLayout(1, 2, 6, 0));
        buttons.add(reset);
        buttons.add(export);
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, buttons.getPreferredSize().height));

        JCheckBox hideFew = new JCheckBox("Hide rows under " + FEW + " samples");
        hideFew.addActionListener(e -> table.setHideLowConfidence(hideFew.isSelected()));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        addLeftAligned(header, title, 4);
        addLeftAligned(header, status, 6);
        addLeftAligned(header, buttons, 2);
        addLeftAligned(header, hideFew, 0);
        return header;
    }

    private static void addLeftAligned(JPanel parent, JComponent child, int gapBelow)
    {
        child.setAlignmentX(LEFT_ALIGNMENT);
        parent.add(child);
        if (gapBelow > 0)
        {
            parent.add(Box.createVerticalStrut(gapBelow));
        }
    }

    private static JTextArea wrappingText(String text)
    {
        JTextArea area = new JTextArea(text);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setBorder(null);
        area.setFont(UIManager.getFont("Label.font"));
        area.setForeground(UIManager.getColor("Label.foreground"));

        area.addComponentListener(new ComponentAdapter()
        {
            private int lastWidth = -1;

            @Override
            public void componentResized(ComponentEvent e)
            {
                if (area.getWidth() != lastWidth)
                {
                    lastWidth = area.getWidth();
                    area.revalidate();
                }
            }
        });
        return area;
    }
}
