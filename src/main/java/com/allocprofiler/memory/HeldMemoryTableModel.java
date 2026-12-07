package com.allocprofiler.memory;

import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/** Memory tab data: one {@link PluginHeld} per row. Used on the Swing EDT only. */
final class HeldMemoryTableModel extends AbstractTableModel
{
    /** The table's columns: header text, value type and how to read each value. */
    enum Column
    {
        PLUGIN("Plugin", String.class, PluginHeld::getName),
        HELD("Held MB", Double.class, PluginHeld::getHeldMb),
        HEAP_PERCENT("% of heap", Double.class, PluginHeld::getHeapPercent),
        OBJECTS("Objects", Long.class, PluginHeld::getObjects),
        GROWTH("Growth MB/h", Double.class, r -> r.getGrowth().isGrowing() ? r.getGrowth().getMbPerHour() : null),
        STEADY("Steady", Boolean.class, r -> r.getGrowth().isSteady());

        private final String header;
        private final Class<?> type;
        private final Function<PluginHeld, Object> value;

        Column(String header, Class<?> type, Function<PluginHeld, Object> value)
        {
            this.header = header;
            this.type = type;
            this.value = value;
        }

    }

    private static final Column[] COLUMNS = Column.values();

    private List<PluginHeld> rows = List.of();

    void setRows(List<PluginHeld> rows)
    {
        this.rows = List.copyOf(rows);
        fireTableDataChanged();
    }

    PluginHeld getRow(int modelIndex)
    {
        return rows.get(modelIndex);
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
    public String getColumnName(int column)
    {
        return COLUMNS[column].header;
    }

    @Override
    public Class<?> getColumnClass(int column)
    {
        return COLUMNS[column].type;
    }

    @Override
    public Object getValueAt(int row, int column)
    {
        return COLUMNS[column].value.apply(rows.get(row));
    }
}