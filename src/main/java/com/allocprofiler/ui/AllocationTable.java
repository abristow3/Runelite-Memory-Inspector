package com.allocprofiler.ui;

import com.allocprofiler.rates.PluginRates;
import com.allocprofiler.ui.AllocationTableModel.Column;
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
import net.runelite.client.ui.PluginPanel;

public final class AllocationTable extends JTable
{
    private final AllocationTableModel model;
    private final TableRowSorter<AllocationTableModel> sorter;

    public AllocationTable(AllocationTableModel model)
    {
        super(model);
        this.model = model;
        this.sorter = new TableRowSorter<>(model);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(Column.AVG.ordinal(), SortOrder.DESCENDING)));
        setRowSorter(sorter);
        setFillsViewportHeight(true);
        getColumnModel().getColumn(Column.PLUGIN.ordinal()).setPreferredWidth(100);

        // Rroom for the two line column headers.
        JTableHeader header = getTableHeader();
        int lineHeight = header.getFontMetrics(header.getFont()).getHeight();
        header.setPreferredSize(new Dimension(PluginPanel.PANEL_WIDTH, lineHeight * 2 + 8));
    }

    public void setHideLowConfidence(boolean hide)
    {
        sorter.setRowFilter(hide ? new ConfidentRowsOnly() : null);
    }

    @Override
    public String getToolTipText(MouseEvent e)
    {
        int viewRow = rowAtPoint(e.getPoint());
        return viewRow < 0 ? null : tooltip(rowAt(viewRow));
    }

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
        String name = r.name().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String text = String.format(Locale.ROOT, "<html><b>%s</b>"
                        + "<br>Now (1s): %.2f MB/s"
                        + "<br>Avg (10s): %.2f MB/s"
                        + "<br>Peak (5s): %.2f MB/s"
                        + "<br>Session avg: %.2f MB/s"
                        + "<br>Total: %,.1f MB (%.1f%% of all)"
                        + "<br>Samples: %,d",
                name, r.nowMbs(), r.avgMbs(), r.peakMbs(), r.sessionMbs(), r.totalMb(), r.sharePct(), r.samples());
        String warning = r.isLowConfidence() ? "<br><i>Few samples: figures are very rough</i>" : "";
        return text + warning + "</html>";
    }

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
