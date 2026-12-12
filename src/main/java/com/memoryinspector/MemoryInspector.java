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
package com.memoryinspector;

import com.memoryinspector.memory.export.MemoryCsvLog;
import com.memoryinspector.memory.heap.AutoDumpPolicy;
import com.memoryinspector.memory.heap.HeapDumper;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.memory.tracking.MemoryProfiler;
import com.memoryinspector.memory.ui.DumpHeapAction;
import com.memoryinspector.memory.ui.MemoryTab;
import com.memoryinspector.common.jvm.HeapMonitor;
import com.memoryinspector.common.plugins.PluginCatalog;
import com.google.inject.Inject;
import com.google.inject.Singleton;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.RuneLite;
import net.runelite.client.plugins.PluginManager;

@Singleton
public class MemoryInspector extends JFrame
{
	private static final Path OUTPUT_FOLDER = RuneLite.RUNELITE_DIR.toPath().resolve("allocation-profiler");
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

	private final PluginManager pluginManager;
	private final MemoryInspectorConfig config;
	private final AutoDumpPolicy autoDump = new AutoDumpPolicy();
	private final HeapDumper dumper = new HeapDumper(OUTPUT_FOLDER);
	private final MemoryTab memoryTab = new MemoryTab();
	private final JCheckBox logCsv = new JCheckBox("Log snapshots to CSV");

	private HeapMonitor heapMonitor;
	private MemoryProfiler memory;
	private MemoryCsvLog memoryLog;

	@Inject
	public MemoryInspector(PluginManager pluginManager, MemoryInspectorConfig config)
	{
		this.pluginManager = pluginManager;
		this.config = config;

		setTitle("RuneLite Memory Inspector");
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter()
		{
			@Override
			public void windowClosing(WindowEvent e)
			{
				close();
			}
		});

		setLayout(new BorderLayout());
		add(buildToolbar(), BorderLayout.NORTH);
		add(memoryTab, BorderLayout.CENTER);
		setPreferredSize(new Dimension(760, 600));
		pack();
	}

	public void toggle()
	{
		if (isVisible())
		{
			close();
		}
		else
		{
			open();
		}
	}

	public void open()
	{
		if (memory == null)
		{
			start();
		}
		setVisible(true);
		toFront();
	}

	public void close()
	{
		stop();
		setVisible(false);
	}

	private JPanel buildToolbar()
	{
		JButton reset = new JButton("Reset");
		reset.addActionListener(e -> reset());
		JButton dump = new JButton("Dump heap");
		dump.addActionListener(new DumpHeapAction(this, () -> memory, config, dumper));
		logCsv.addActionListener(e -> toggleLogging());

		JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
		toolbar.add(reset);
		toolbar.add(dump);
		toolbar.add(logCsv);
		return toolbar;
	}

	private void start()
	{
		PluginCatalog catalog = new PluginCatalog(pluginManager);
		heapMonitor = new HeapMonitor();
		heapMonitor.start();
		memory = new MemoryProfiler(catalog.owners(), heapMonitor, config, dumper, autoDump,
			r -> SwingUtilities.invokeLater(() -> show(r)));
		memory.start();
	}

	private void stop()
	{
		if (memory == null)
		{
			return;
		}
		memory.close();
		heapMonitor.close();
		memory = null;
		heapMonitor = null;
		logCsv.setSelected(false);
		toggleLogging();
	}

	private void reset()
	{
		if (memory != null)
		{
			heapMonitor.reset();
			memory.reset();
		}
	}

	private void show(MemoryReport report)
	{
		// Reports still queued when the window closed are dropped.
		if (memory == null)
		{
			return;
		}
		memoryTab.display(report);
		if (memoryLog != null)
		{
			try
			{
				memoryLog.append(report);
			}
			catch (IOException ex)
			{
				loggingFailed(ex);
			}
		}
	}

	private void toggleLogging()
	{
		if (!logCsv.isSelected())
		{
			memoryLog = null;
			return;
		}
		String stamp = LocalDateTime.now().format(STAMP);
		memoryLog = new MemoryCsvLog(OUTPUT_FOLDER.resolve("memory-log-" + stamp + ".csv"));
		logCsv.setToolTipText("Writing to " + OUTPUT_FOLDER);
	}

	private void loggingFailed(IOException ex)
	{
		logCsv.setSelected(false);
		toggleLogging();
		JOptionPane.showMessageDialog(this, "Could not write log:\n" + ex.getMessage(), "Logging stopped",
			JOptionPane.ERROR_MESSAGE);
	}
}
