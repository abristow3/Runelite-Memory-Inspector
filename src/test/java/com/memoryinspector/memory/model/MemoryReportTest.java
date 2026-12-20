package com.memoryinspector.memory.model;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class MemoryReportTest
{
	private static final Growth STEADY_99 = new Growth(99, 1.0, 6);
	private static final Growth FLAT = new Growth(0.5, 0.1, 6);

	@Test
	public void unattributedIsLiveHeapGrowthMinusGrowingPlugins()
	{
		MemoryReport report = report(new Growth(165, 0.95, 6),
				new PluginHeld("Leaky", 15, 3.8, 106_002, STEADY_99),
				new PluginHeld("Quest Helper", 2, 0.5, 63_318, FLAT));

		assertEquals(66, report.unattributedGrowth(), 0.001);
	}

	@Test
	public void noUnattributedGrowthWhenTheHeapIsNotGrowing()
	{
		MemoryReport report = report(FLAT, new PluginHeld("Leaky", 15, 3.8, 106_002, STEADY_99));

		assertEquals(0, report.unattributedGrowth(), 0);
	}

	@Test
	public void neverNegativeWhenPluginsExplainMoreThanTheHeap()
	{
		MemoryReport report = report(new Growth(50, 0.9, 6), new PluginHeld("Leaky", 15, 3.8, 106_002, STEADY_99));

		assertEquals(0, report.unattributedGrowth(), 0);
	}

	private static MemoryReport report(Growth liveHeap, PluginHeld... rows)
	{
		return new MemoryReport(List.of(rows), 6, null, liveHeap, null, 0, "", 30, 15, 7);
	}
}