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

import com.memoryinspector.memory.heap.ClassHistogram;
import com.memoryinspector.common.plugins.PackageOwners;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.Value;

@Value
public class HeldSnapshot
{
	long takenAtMillis;
	long liveHeapBytes;
	long pauseMillis;
	Map<String, Long> bytesByOwner;
	Map<String, Long> objectsByOwner;

	public static HeldSnapshot of(List<ClassUsage> histogram, PackageOwners owners, long takenAtMillis,
		long liveHeapBytes, long pauseMillis)
	{
		Map<String, Long> bytes = new HashMap<>();
		Map<String, Long> objects = new HashMap<>();
		for (ClassUsage usage : histogram)
		{
			String ownerClass = ClassHistogram.ownerClass(usage.getClassName());
			Optional<String> owner = ownerClass.isEmpty() ? Optional.empty() : owners.ownerOf(ownerClass);
			owner.ifPresent(name ->
			{
				bytes.merge(name, usage.getBytes(), Long::sum);
				objects.merge(name, usage.getInstances(), Long::sum);
			});
		}
		return new HeldSnapshot(takenAtMillis, liveHeapBytes, pauseMillis, bytes, objects);
	}

	public long bytes(String owner)
	{
		return bytesByOwner.getOrDefault(owner, 0L);
	}

	public long objects(String owner)
	{
		return objectsByOwner.getOrDefault(owner, 0L);
	}

	public double heapPercent(String owner)
	{
		return liveHeapBytes > 0 ? 100.0 * bytes(owner) / liveHeapBytes : 0;
	}

	public long pluginBytes()
	{
		return bytesByOwner.values().stream().mapToLong(Long::longValue).sum();
	}
}
