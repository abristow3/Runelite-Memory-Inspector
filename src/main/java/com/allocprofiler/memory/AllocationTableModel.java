package com.allocprofiler.memory;

import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/** Table data: one {@link PluginRates} per row. Used on the Swing EDT only. */
final class AllocationTableModel extends AbstractTableModel
{
	/**
	 * The table's columns: header text, value type and how to read each value.
	 * Headers use HTML so they wrap onto two lines in narrow columns.
	 */
	enum Column
	{
		PLUGIN("Plugin", String.class, PluginRates::getName),
		AVG(twoLines("Avg", "MB/s"), Double.class, r -> round(r.getAvgMbs(), 2)),
		PEAK(twoLines("Peak", "MB/s"), Double.class, r -> round(r.getPeakMbs(), 2)),
		SHARE(twoLines("Share", "%"), Double.class, r -> round(r.getSharePct(), 1));

		private final String header;
		private final Class<?> type;
		private final Function<PluginRates, Object> value;

		Column(String header, Class<?> type, Function<PluginRates, Object> value)
		{
			this.header = header;
			this.type = type;
			this.value = value;
		}

		private static String twoLines(String first, String second)
		{
			return "<html><center>" + first + "<br>" + second + "</center></html>";
		}

		private static double round(double value, int decimals)
		{
			double scale = Math.pow(10, decimals);
			return Math.round(value * scale) / scale;
		}
	}

	private static final Column[] COLUMNS = Column.values();

	private List<PluginRates> rows = List.of();

	void setRows(List<PluginRates> rows)
	{
		this.rows = List.copyOf(rows);
		fireTableDataChanged();
	}

	PluginRates getRow(int modelIndex)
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
