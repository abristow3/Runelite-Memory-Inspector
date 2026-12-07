package com.allocprofiler.memory;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class CsvExporterTest
{
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void quotesFieldsThatNeedIt()
	{
		assertEquals("plain", CsvExporter.quote("plain"));
		assertEquals("\"a, b\"", CsvExporter.quote("a, b"));
		assertEquals("\"say \"\"hi\"\"\"", CsvExporter.quote("say \"hi\""));
	}

	@Test
	public void writesMetadataHeaderAndRowsBiggestFirst() throws IOException
	{
		Path file = tmp.newFile("out.csv").toPath();
		Map<String, String> meta = new LinkedHashMap<>();
		meta.put("os", "Linux, x64");
		List<PluginRates> rows = List.of(
				new PluginRates("Small", 0, 0, 0, 0, 1, 10, 2),
				new PluginRates("Big", 1, 1, 1, 1, 9, 90, 50));

		CsvExporter.write(file, rows, meta);

		List<String> lines = Files.readAllLines(file);
		assertEquals("# os,\"Linux, x64\"", lines.get(0));
		assertEquals(CsvExporter.HEADER, lines.get(1));
		// 50 samples: ±14.1% typical, ±30.3% at most. 2 samples: ±70.7%, ±143.4%.
		assertEquals("Big,1.000,1.000,1.000,1.000,9.000,90.00,50,false,14.1,30.3", lines.get(2));
		assertEquals("Small,0.000,0.000,0.000,0.000,1.000,10.00,2,true,70.7,143.4", lines.get(3));
	}
}
