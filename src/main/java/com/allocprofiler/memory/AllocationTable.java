package com.allocprofiler.memory;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;
import javax.swing.JTable;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * The per-plugin table: sorted by average rate, with hover tooltips holding
 * the figures there's no room for, dimmed low-confidence rows and an option
 * to hide them.
 */
final class AllocationTable extends JTable
{
    private final AllocationTableModel model;
    private final TableRowSorter<AllocationTableModel> sorter;

    AllocationTable(AllocationTableModel model)
    {
        super(model);
        this.model = model;
        this.sorter = new TableRowSorter<>(model);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(AllocationTableModel.Column.AVG.ordinal(), SortOrder.DESCENDING)));
        setRowSorter(sorter);
        setFillsViewportHeight(true);
        getColumnModel().getColumn(AllocationTableModel.Column.PLUGIN.ordinal()).setPreferredWidth(100);

        // Room for the two-line column headers.
        JTableHeader header = getTableHeader();
        int lineHeight = header.getFontMetrics(header.getFont()).getHeight();
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, lineHeight * 2 + 8));
    }

    void setHideLowConfidence(boolean hide)
    {
        sorter.setRowFilter(hide ? new ConfidentRowsOnly() : null);
    }

    @Override
    public String getToolTipText(MouseEvent e)
    {
        int viewRow = rowAtPoint(e.getPoint());
        return viewRow < 0 ? null : tooltip(rowAt(viewRow));
    }

    /** Greys out low-sample rows, whatever colours the theme uses. */
    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column)
    {
        Component c = super.prepareRenderer(renderer, row, column);
        if (!isRowSelected(row))
        {
            boolean dim = rowAt(row).isLowConfidence();
            c.setForeground(dim ? blend(getForeground(), getBackground()) : getForeground());
        }
        return c;
    }

    private PluginRates rowAt(int viewRow)
    {
        return model.getRow(convertRowIndexToModel(viewRow));
    }

    static String tooltip(PluginRates r)
    {
        String name = r.getName().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String text = String.format(Locale.ROOT, "<html><b>%s</b>"
                        + "<br>Now (5s): %.2f MB/s"
                        + "<br>Avg (20s): %.2f MB/s"
                        + "<br>Peak (5s): %.2f MB/s"
                        + "<br>Session avg: %.2f MB/s"
                        + "<br>Total: %,.1f MB (%.1f%% of all)"
                        + "<br>Samples: %,d"
                        + "<br>Likely error: ±%.0f%% (up to ±%.0f%%)",
                name, r.getNowMbs(), r.getAvgMbs(), r.getPeakMbs(), r.getSessionMbs(), r.getTotalMb(), r.getSharePct(), r.getSamples(),
                Math.min(r.typicalErrorPct(), 999), Math.min(r.worstErrorPct(), 999));
        String warning = r.isLowConfidence() ? "<br><i>Few samples: figures are very rough</i>" : "";
        return text + warning + "</html>";
    }

    /** Halfway between two colours: dimmed text that suits light or dark themes. */
    private static Color blend(Color a, Color b)
    {
        return new Color((a.getRed() + b.getRed()) / 2, (a.getGreen() + b.getGreen()) / 2,
                (a.getBlue() + b.getBlue()) / 2);
    }

    private static final class ConfidentRowsOnly extends RowFilter<AllocationTableModel, Integer>
    {
        @Override
        public boolean include(Entry<? extends AllocationTableModel, ? extends Integer> entry)
        {
            return !entry.getModel().getRow(entry.getIdentifier()).isLowConfidence();
        }
    }
}