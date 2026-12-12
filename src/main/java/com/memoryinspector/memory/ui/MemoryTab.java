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

import com.memoryinspector.common.ui.TextAreas;
import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.memory.tracking.HeldMemoryTracker;
import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public final class MemoryTab extends JPanel
{
	/** legend footer will print out like this
	 * Held: the plugin's own objects, not Strings or collections it holds.
	 * Growth: trend over the last 6 snapshots, shown from 1 MB/hour.
	 * Steady: consistent growth, the sign of a leak.
	 */
	private static final String LEGEND = "Held: the plugin's own objects, not Strings or collections it holds.\n"
			+ "Growth: trend over the last " + HeldMemoryTracker.TREND_SNAPSHOTS + " snapshots, shown from "
			+ (int) Growth.MIN_GROWTH_MB_PER_HOUR + " MB/hour.\n" + "Steady: consistent growth, the sign of a leak.";

	private final HeldMemoryTableModel model = new HeldMemoryTableModel();
	private final JTextArea summary = TextAreas.plain("Waiting for the first snapshot…");

	public MemoryTab()
	{
		super(new BorderLayout(0, 6));
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		add(summary, BorderLayout.NORTH);
		add(new JScrollPane(new HeldMemoryTable(model)), BorderLayout.CENTER);
		add(TextAreas.wrapping(LEGEND), BorderLayout.SOUTH);
	}

	public void display(MemoryReport report)
	{
		model.setRows(report.getRows());
		summary.setText(MemorySummaryFormatter.format(report));
	}
}