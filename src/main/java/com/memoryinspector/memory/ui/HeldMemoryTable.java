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

import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.PluginHeld;
import java.awt.event.MouseEvent;
import java.util.Locale;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;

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

	static String formatMb(Double mb)
	{
		if (mb == null)
		{
			return "";
		}
		return mb > 0 && mb < 0.05 ? "<0.1" : String.format(Locale.ROOT, "%.1f", mb);
	}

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

	private static String tooltip(PluginHeld r)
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
