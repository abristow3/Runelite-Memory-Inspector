package com.allocprofiler.memory;

import com.allocprofiler.AllocationProfilerConfig;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Locale;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Confirms, then takes a heap dump on the memory thread and reports where it went. */
final class DumpHeapAction implements ActionListener
{
	private final Component parent;
	private final Supplier<MemoryProfiler> profiler;
	private final AllocationProfilerConfig config;
	private final HeapDumper dumper;

	DumpHeapAction(Component parent, Supplier<MemoryProfiler> profiler, AllocationProfilerConfig config,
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
