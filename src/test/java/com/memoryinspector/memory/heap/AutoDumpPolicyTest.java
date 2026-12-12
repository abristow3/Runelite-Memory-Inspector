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
package com.memoryinspector.memory.heap;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.memoryinspector.common.jvm.GcPauseStats;
import com.memoryinspector.common.jvm.HeapAfterGc;
import com.memoryinspector.common.jvm.HeapStats;
import java.util.Optional;
import org.junit.Test;

public class AutoDumpPolicyTest
{
	private static final long MB = 1 << 20;

	@Test
	public void autoDumpFiresOnceAboveTheThreshold()
	{
		AutoDumpPolicy policy = new AutoDumpPolicy();
		HeapStats below = heap(80);
		HeapStats above = heap(95);

		assertFalse(policy.shouldDump(true, 90, below));
		assertFalse(policy.shouldDump(false, 90, above));
		assertTrue(policy.shouldDump(true, 90, above));
		policy.markFired();
		assertFalse(policy.shouldDump(true, 90, above));
	}

	private static HeapStats heap(long afterGcPercent)
	{
		long afterGc = afterGcPercent * 10 * MB;
		return new HeapStats(afterGc, 1000 * MB, 1000 * MB, Optional.of(HeapAfterGc.first(afterGc)),
			new GcPauseStats(1, 1, 1, 0), "G1");
	}
}
