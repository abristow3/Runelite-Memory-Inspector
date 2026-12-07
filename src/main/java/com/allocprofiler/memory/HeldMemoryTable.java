package com.allocprofiler.memory;

import java.awt.event.MouseEvent;
import java.util.Locale;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

/**
 * The Memory tab's table, already ranked by growth; clicking a header sorts
 * by that column instead. Hover a row for its details.
 */
final class HeldMemoryTable extends JTable
{
    private final HeldMemoryTableModel model;

    HeldMemoryTable(HeldMemoryTableModel model)
    {
        super(model);
        this.model = model;
        setRowSorter(new TableRowSorter<>(model));
        setFillsViewportHeight(true);
        getColumnModel().getColumn(HeldMemoryTableModel.Column.PLUGIN.ordinal()).setPreferredWidth(220);
        getColumnModel().getColumn(HeldMemoryTableModel.Column.HELD.ordinal()).setCellRenderer(new Megabytes());
        getColumnModel().getColumn(HeldMemoryTableModel.Column.GROWTH.ordinal()).setCellRenderer(new Megabytes());
        getColumnModel().getColumn(HeldMemoryTableModel.Column.HEAP_PERCENT.ordinal()).setCellRenderer(new Percent());
    }

    @Override
    public String getToolTipText(MouseEvent e)
    {
        int viewRow = rowAtPoint(e.getPoint());
        return viewRow < 0 ? null : tooltip(model.getRow(convertRowIndexToModel(viewRow)));
    }

    /** One decimal place, with "<0.1" for amounts that would otherwise read as zero. */
    static String formatMb(Double mb)
    {
        if (mb == null)
        {
            return "";
        }
        return mb > 0 && mb < 0.05 ? "<0.1" : String.format(Locale.ROOT, "%.1f", mb);
    }

    /** A percentage to two decimal places, with "<0.01%" for shares that would otherwise read as zero. */
    static String formatPercent(Double percent)
    {
        if (percent == null)
        {
            return "";
        }
        return percent > 0 && percent < 0.005 ? "<0.01%" : String.format(Locale.ROOT, "%.2f%%", percent);
    }

    private static final class Percent extends DefaultTableCellRenderer
    {
        Percent()
        {
            setHorizontalAlignment(SwingConstants.RIGHT);
        }

        @Override
        protected void setValue(Object value)
        {
            setText(formatPercent((Double) value));
        }
    }

    private static final class Megabytes extends DefaultTableCellRenderer
    {
        Megabytes()
        {
            setHorizontalAlignment(SwingConstants.RIGHT);
        }

        @Override
        protected void setValue(Object value)
        {
            setText(formatMb((Double) value));
        }
    }

    static String tooltip(PluginHeld r)
    {
        Growth g = r.getGrowth();
        String name = r.getName().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        String trend = g.getPoints() < Growth.MIN_POINTS
                ? "<br>Growth: needs " + Growth.MIN_POINTS + " snapshots"
                : !g.isGrowing()
                ? "<br>Growth: none (under " + (int) Growth.MIN_GROWTH_MB_PER_HOUR + " MB/hour)"
                : String.format(Locale.ROOT, "<br>Growth: %.1f MB/hour over the last %d snapshots<br>Straight-line fit: %.0f%%%s",
                g.getMbPerHour(), g.getPoints(), g.getSteadiness() * 100, g.isSteady() ? " (steady)" : "");
        return String.format(Locale.ROOT, "<html><b>%s</b><br>Held: %s MB in %,d objects (%s of the live heap)%s"
                        + "<br><i>Counts the plugin's own objects only; strings, arrays and<br>"
                        + "collections it holds are counted under Java's own classes.</i></html>",
                name, formatMb(r.getHeldMb()), r.getObjects(), formatPercent(r.getHeapPercent()), trend);
    }
}