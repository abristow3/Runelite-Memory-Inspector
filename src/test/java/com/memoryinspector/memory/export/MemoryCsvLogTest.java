package com.memoryinspector.memory.export;

import static org.junit.Assert.assertEquals;

import com.memoryinspector.memory.model.Growth;
import com.memoryinspector.memory.model.HeldSnapshot;
import com.memoryinspector.memory.model.MemoryReport;
import com.memoryinspector.memory.model.PluginHeld;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class MemoryCsvLogTest
{
	private static final long MB = 1 << 20;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void logsTheGrowthTheTableShows() throws IOException
	{
		HeldSnapshot snapshot = new HeldSnapshot(1000, 400 * MB, 100, Map.of("Leaky", 15 * MB), Map.of("Leaky", 106_002L));
		PluginHeld row = new PluginHeld("Leaky", 15.0, 3.75, 106_002, new Growth(98.9, 0.99, 6));
		MemoryReport report = new MemoryReport(List.of(row), 6, snapshot, Growth.none(), null, 0, "", 30, 15, 7);
		Path file = tmp.getRoot().toPath().resolve("log.csv");

		new MemoryCsvLog(file, Map.of()).append(report);

		List<String> lines = Files.readAllLines(file);
		assertEquals("taken_at_ms,live_heap_mb,pause_ms,plugin,held_mb,objects,heap_pct,growth_mb_per_h,growing,steady,dropped_frames",
				lines.get(0));
		assertEquals("1000,400.0,100,Leaky,15.000,106002,3.7500,98.90,true,true,7", lines.get(1));
	}

	@Test
	public void writesRunDetailsAboveTheHeader() throws IOException
	{
		HeldSnapshot snapshot = new HeldSnapshot(1000, 400 * MB, 100, Map.of(), Map.of());
		MemoryReport report = new MemoryReport(List.of(), 1, snapshot, Growth.none(), null, 0, "", 30, 15, 7);
		Map<String, String> details = new LinkedHashMap<>();
		details.put("snapshot_interval_s", "30");
		details.put("java_vendor", "Eclipse Adoptium");
		Path file = tmp.getRoot().toPath().resolve("log.csv");

		new MemoryCsvLog(file, details).append(report);

		List<String> lines = Files.readAllLines(file);
		assertEquals("# snapshot_interval_s,30", lines.get(0));
		assertEquals("# java_vendor,Eclipse Adoptium", lines.get(1));
		assertEquals("taken_at_ms", lines.get(2).split(",")[0]);
	}
}