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