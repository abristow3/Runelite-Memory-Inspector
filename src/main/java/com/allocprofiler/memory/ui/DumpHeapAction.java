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
package com.allocprofiler.memory.ui;

import com.allocprofiler.AllocationProfilerConfig;
import com.allocprofiler.memory.heap.HeapDumper;
import com.allocprofiler.memory.tracking.MemoryProfiler;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Locale;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public final class DumpHeapAction implements ActionListener
{
	private final Component parent;
	private final Supplier<MemoryProfiler> profiler;
	private final AllocationProfilerConfig config;
	private final HeapDumper dumper;

	public DumpHeapAction(Component parent, Supplier<MemoryProfiler> profiler, AllocationProfilerConfig config,
		HeapDumper dumper)
	{
		this.parent = parent;
		this.profiler = profiler;
		this.config = config;
		this.dumper = dumper;
	}

	@Override
	public void actionPerformed(ActionEvent e)
	{
		MemoryProfiler memory = profiler.get();
		if (memory == null)
		{
			return;
		}
		long sizeMb = HeapDumper.estimatedBytes(config.compressHeapDumps()) >> 20;
		String question = String.format(Locale.ROOT, "Save everything in memory to a file for Eclipse Memory Analyzer?%n%n"
			+ "The client will freeze for several seconds, and the file will be about %,d MB.%nFolder: %s",
			sizeMb, dumper.folder());
		if (JOptionPane.showConfirmDialog(parent, question, "Dump heap", JOptionPane.OK_CANCEL_OPTION)
			!= JOptionPane.OK_OPTION)
		{
			return;
		}
		JButton button = (JButton) e.getSource();
		button.setEnabled(false);
		memory.dumpNow(status -> SwingUtilities.invokeLater(() ->
		{
			button.setEnabled(true);
			JOptionPane.showMessageDialog(parent, status, "Dump heap", JOptionPane.INFORMATION_MESSAGE);
		}));
	}
}
