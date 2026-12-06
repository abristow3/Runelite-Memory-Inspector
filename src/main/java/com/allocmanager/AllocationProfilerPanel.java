package com.allocprofiler;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import net.runelite.client.ui.PluginPanel;

class AllocationProfilerPanel extends PluginPanel
{
    /**
     * One plugin's figures. Rates are MB/s: now = last second, avg = ~10s
     * smoothed, peak = highest 5s rate since reset, session = total / time.
     */
    record Row(String name, double nowMbs, double avgMbs, double peakMbs, double sessionMbs,
               double totalMb, double sharePct, long samples)
    {
    }

    /** Below this many credited events, a plugin's figures are rough. */
    static final int FEW_SAMPLES = 5;

    private static class Model extends AbstractTableModel
    {
        // HTML lets the header text wrap onto two lines in narrow columns.
        private static final String[] COLUMNS = {
                "Plugin",
                "<html><center>Avg<br>MB/s</center></html>",
                "<html><center>Peak<br>MB/s</center></html>",
                "<html><center>Share<br>%</center></html>",
        };
        private List<Row> rows = new ArrayList<>();

        void setRows(List<Row> rows)
        {
            this.rows = rows;
            fireTableDataChanged();
        }

        List<Row> getRows()
        {
            return rows;
        }

        @Override
        public int getRowCount()
        {
            return rows.size();
        }

        @Override
        public int getColumnCount()
        {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int c)
        {
            return COLUMNS[c];
        }

        @Override
        public Class<?> getColumnClass(int c)
        {
            return c == 0 ? String.class : Double.class;
        }

        @Override
        public Object getValueAt(int r, int c)
        {
            Row row = rows.get(r);
            return switch (c)
            {
                case 0 -> row.name();
                case 1 -> round(row.avgMbs());
                case 2 -> round(row.peakMbs());
                default -> Math.round(row.sharePct() * 10) / 10.0;
            };
        }

        private static double round(double v)
        {
            return Math.round(v * 100) / 100.0;
        }
    }

    private final Model model = new Model();
    private final JTextArea status = wrappingText("");
    private Map<String, String> metadata = Map.of();

    AllocationProfilerPanel(Runnable onReset)
    {
        super(false);
        setLayout(new BorderLayout(0, 6));
        setBorder(new EmptyBorder(8, 8, 8, 8));

        // Header: title, wrapped status line, then the buttons on their own row
        // so the text gets the full panel width.
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));

        JLabel title = new JLabel("Allocation Profiler");
        title.setFont(title.getFont().deriveFont(Font.BOLD));
        title.setAlignmentX(LEFT_ALIGNMENT);
        setStatus("Waiting for data…");

        JButton reset = new JButton("Reset");
        reset.addActionListener(e -> onReset.run());
        JButton export = new JButton("Export CSV");
        export.addActionListener(e -> exportCsv());

        JCheckBox hideFew = new JCheckBox("Hide rows under " + FEW_SAMPLES + " samples");
        hideFew.setAlignmentX(LEFT_ALIGNMENT);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 6, 0));
        buttons.add(reset);
        buttons.add(export);
        buttons.setAlignmentX(LEFT_ALIGNMENT);
        buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE, buttons.getPreferredSize().height));

        top.add(title);
        top.add(Box.createVerticalStrut(4));
        top.add(status);
        top.add(Box.createVerticalStrut(6));
        top.add(buttons);
        top.add(Box.createVerticalStrut(2));
        top.add(hideFew);

        JTable table = new JTable(model)
        {
            @Override
            public String getToolTipText(MouseEvent e)
            {
                int viewRow = rowAtPoint(e.getPoint());
                if (viewRow < 0)
                {
                    return null;
                }
                return tooltip(model.getRows().get(convertRowIndexToModel(viewRow)));
            }

            /** Greys out low-sample rows, whatever colours the theme uses. */
            @Override
            public Component prepareRenderer(TableCellRenderer renderer, int row, int column)
            {
                Component c = super.prepareRenderer(renderer, row, column);
                if (!isRowSelected(row))
                {
                    Row data = model.getRows().get(convertRowIndexToModel(row));
                    c.setForeground(data.samples() < FEW_SAMPLES ? blend(getForeground(), getBackground()) : getForeground());
                }
                return c;
            }
        };
        TableRowSorter<Model> sorter = new TableRowSorter<>(model);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(1, SortOrder.DESCENDING)));
        table.setRowSorter(sorter);

        RowFilter<Model, Integer> enoughSamples = new RowFilter<>()
        {
            @Override
            public boolean include(Entry<? extends Model, ? extends Integer> entry)
            {
                return model.getRows().get(entry.getIdentifier()).samples() >= FEW_SAMPLES;
            }
        };
        hideFew.addActionListener(e -> sorter.setRowFilter(hideFew.isSelected() ? enoughSamples : null));
        table.getColumnModel().getColumn(0).setPreferredWidth(100);
        table.setFillsViewportHeight(true);

        // Room for the two-line column titles.
        JTableHeader header = table.getTableHeader();
        int lineHeight = header.getFontMetrics(header.getFont()).getHeight();
        header.setPreferredSize(new Dimension(PANEL_WIDTH, lineHeight * 2 + 8));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(PANEL_WIDTH, 500));

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(wrappingText("Avg: last 10s. Peak: highest 5s rate since reset. "
                        + "Share: % of all allocation since reset. Grey rows have under "
                        + FEW_SAMPLES + " samples, too few to trust. Hover a row for more.\n\n"
                        + "\"After GC\" creeping upward over a long session can mean a leak. "
                        + "Long GC pauses are felt as stutter. Allocation figures are estimates, "
                        + "not memory held."),
                BorderLayout.SOUTH);
    }

    /** Must be called on the Swing EDT. */
    void update(List<Row> rows, String summary, Map<String, String> metadata)
    {
        model.setRows(rows);
        this.metadata = metadata;
        setStatus(summary);
    }

    private void setStatus(String text)
    {
        status.setText(text);
    }

    private static String tooltip(Row r)
    {
        StringBuilder sb = new StringBuilder("<html><b>")
                .append(r.name().replace("&", "&amp;").replace("<", "&lt;"))
                .append("</b>")
                .append(String.format(Locale.ROOT, "<br>Now (1s): %.2f MB/s", r.nowMbs()))
                .append(String.format(Locale.ROOT, "<br>Avg (10s): %.2f MB/s", r.avgMbs()))
                .append(String.format(Locale.ROOT, "<br>Peak (5s): %.2f MB/s", r.peakMbs()))
                .append(String.format(Locale.ROOT, "<br>Session avg: %.2f MB/s", r.sessionMbs()))
                .append(String.format(Locale.ROOT, "<br>Total: %,.1f MB (%.1f%% of all)", r.totalMb(), r.sharePct()))
                .append(String.format(Locale.ROOT, "<br>Samples: %,d", r.samples()));
        if (r.samples() < FEW_SAMPLES)
        {
            sb.append("<br><i>Few samples: figures are very rough</i>");
        }
        return sb.append("</html>").toString();
    }

    /**
     * Read-only text that wraps at word boundaries to whatever width the layout
     * gives it, styled to look like a label.
     */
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
        area.setAlignmentX(LEFT_ALIGNMENT);
        // Its height depends on its width, which is only known after the first
        // layout pass, so lay the parent out again whenever the width changes.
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

    /**
     * Saves a snapshot, biggest total first, with session details. Includes
     * low-sample rows even when hidden, flagged in the low_confidence column.
     */
    private void exportCsv()
    {
        // Copy first so the file reflects the moment the button was clicked.
        List<Row> rows = new ArrayList<>(model.getRows());
        Map<String, String> meta = metadata;
        rows.sort(Comparator.comparingDouble(Row::totalMb).reversed());

        LocalDateTime now = LocalDateTime.now();
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export allocation snapshot");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        chooser.setSelectedFile(new File("allocation-profile-"
                + now.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".csv"));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
        {
            return;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".csv"))
        {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }

        try
        {
            writeCsv(file, rows, meta);
        }
        catch (IOException ex)
        {
            JOptionPane.showMessageDialog(this, "Could not write file:\n" + ex.getMessage(),
                    "Export failed", JOptionPane.ERROR_MESSAGE);
            return;
        }
        JOptionPane.showMessageDialog(this, "Saved " + rows.size() + " rows to\n" + file.getAbsolutePath(),
                "Export complete", JOptionPane.INFORMATION_MESSAGE);
    }

    static void writeCsv(File file, List<Row> rows, Map<String, String> meta) throws IOException
    {
        try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8))
        {
            // Session details as "# key,value" lines. Spreadsheets show them as
            // rows above the table; pandas skips them with comment='#'.
            for (Map.Entry<String, String> e : meta.entrySet())
            {
                out.println("# " + e.getKey() + "," + csv(e.getValue()));
            }
            out.println("plugin,now_1s_mb_per_s,avg_10s_mb_per_s,peak_5s_mb_per_s,session_avg_mb_per_s,"
                    + "total_mb,share_pct,samples,low_confidence");
            for (Row r : rows)
            {
                out.printf(Locale.ROOT, "%s,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%d,%b%n",
                        csv(r.name()), r.nowMbs(), r.avgMbs(), r.peakMbs(), r.sessionMbs(),
                        r.totalMb(), r.sharePct(), r.samples(), r.samples() < FEW_SAMPLES);
            }
        }
    }

    /** Halfway between two colours: dimmed text that suits light or dark themes. */
    private static Color blend(Color a, Color b)
    {
        return new Color((a.getRed() + b.getRed()) / 2, (a.getGreen() + b.getGreen()) / 2,
                (a.getBlue() + b.getBlue()) / 2);
    }

    /** Quotes a CSV field when it contains a comma, quote or newline. */
    private static String csv(String s)
    {
        if (s.contains(",") || s.contains("\"") || s.contains("\n"))
        {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}