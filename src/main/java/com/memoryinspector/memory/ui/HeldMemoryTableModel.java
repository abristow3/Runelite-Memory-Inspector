/*
 * Copyright (c) 2026, Alex Bristow <https://github.com/abristow3>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.memoryinspector.memory.ui;

import com.memoryinspector.memory.model.PluginHeld;
import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

final class HeldMemoryTableModel extends AbstractTableModel
{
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
