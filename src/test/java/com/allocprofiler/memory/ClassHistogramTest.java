package com.allocprofiler.memory;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.Test;

public class ClassHistogramTest
{
	/** Trimmed real output from Java 21's GC.class_histogram. */
	private static final String SAMPLE = String.join("\n",
		" num     #instances         #bytes  class name (module)",
		"-------------------------------------------------------",
		"   1:       3001078      144041224  [I (java.base@21.0.13.1)",
		"   2:          2345       16592352  [Ljava.lang.Object; (java.base@21.0.13.1)",
		"   3:         12000        1728000  com.leakytest.LeakedRecord",
		"   4:            10           1440  [Lcom.leakytest.LeakedRecord;",
		"   5:             3            144  com.leakytest.LeakyTestPlugin$$Lambda/0x000001f0",
		"   6:        210685        5056440  java.lang.String (java.base@21.0.13.1)",
		"Total       3226121      167419600");

	@Test
	public void parsesEveryClassRowAndSkipsHeaderAndTotal()
	{
		List<ClassUsage> rows = ClassHistogram.parse(SAMPLE);
		assertEquals(6, rows.size());
		assertEquals(new ClassUsage("[I", 3001078, 144041224), rows.get(0));
		assertEquals("com.leakytest.LeakedRecord", rows.get(2).getClassName());
	}

	@Test
	public void objectArraysCountTowardsTheirElementClass()
	{
		assertEquals("com.leakytest.LeakedRecord", ClassHistogram.ownerClass("[Lcom.leakytest.LeakedRecord;"));
		assertEquals("com.x.Y", ClassHistogram.ownerClass("[[Lcom.x.Y;"));
		assertEquals("", ClassHistogram.ownerClass("[I"));
		assertEquals("java.lang.String", ClassHistogram.ownerClass("java.lang.String"));
	}

	@Test
	public void snapshotGroupsClassesByPlugin()
	{
		PackageOwners owners = new PackageOwners(Map.of("com.leakytest", "Leaky Test Plugin"));
		HeldSnapshot s = HeldSnapshot.of(ClassHistogram.parse(SAMPLE), owners, 0, 0, 0);

		assertEquals(1728000 + 1440 + 144, s.bytes("Leaky Test Plugin"));
		assertEquals(12000 + 10 + 3, s.objects("Leaky Test Plugin"));
		assertEquals(1, s.getBytesByOwner().size());
	}
}
