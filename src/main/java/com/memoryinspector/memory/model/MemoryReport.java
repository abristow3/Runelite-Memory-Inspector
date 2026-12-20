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

import com.memoryinspector.common.jvm.HeapStats;
import com.memoryinspector.common.util.ByteUnits;
import java.util.List;
import lombok.Value;

@Value
public class MemoryReport
{
	public static final double MIN_UNATTRIBUTED_MB_PER_HOUR = 10.0;

	List<PluginHeld> rows;
	int snapshots;
	HeldSnapshot latest;
	Growth liveHeapGrowth;
	HeapStats heap;
	long nextSnapshotAtMillis;
	String dumpStatus;
	int snapshotIntervalSeconds;
	int trendWindowMinutes;
	int droppedFrames;

	public boolean hasTrend()
	{
		return snapshots >= Growth.MIN_POINTS;
	}

	public double unattributedGrowth()
	{
		if (!liveHeapGrowth.isGrowing())
		{
			return 0;
		}
		double attributed = rows.stream()
				.map(PluginHeld::getGrowth)
				.filter(Growth::isGrowing)
				.mapToDouble(Growth::getMbPerHour)
				.sum();
		return Math.max(0, liveHeapGrowth.getMbPerHour() - attributed);
	}

	public double hoursUntilFull()
	{
		double growth = liveHeapGrowth.getMbPerHour();
		if (latest == null || !liveHeapGrowth.isGrowing() || heap.getMaxBytes() <= 0)
		{
			return Double.NaN;
		}
		return ByteUnits.toMb(heap.getMaxBytes() - latest.getLiveHeapBytes()) / growth;
	}
}
