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
package com.memoryinspector.common.jvm;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import javax.management.ListenerNotFoundException;
import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

public final class HeapMonitor implements AutoCloseable
{
	private final Set<String> heapPools;
	private final String collectorNames;
	private final GcStatistics statistics = new GcStatistics(System.currentTimeMillis());
	private final List<Runnable> unregisterActions = new ArrayList<>();

	public HeapMonitor()
	{
		heapPools = ManagementFactory.getMemoryPoolMXBeans().stream()
			.filter(pool -> pool.getType() == MemoryType.HEAP)
			.map(MemoryPoolMXBean::getName)
			.collect(Collectors.toUnmodifiableSet());
		collectorNames = ManagementFactory.getGarbageCollectorMXBeans().stream()
			.map(GarbageCollectorMXBean::getName)
			.collect(Collectors.joining(" + "));
	}

	public synchronized void start()
	{
		if (!unregisterActions.isEmpty())
		{
			return;
		}
		NotificationListener listener = this::onNotification;
		for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans())
		{
			if (gc instanceof NotificationEmitter)
			{
				NotificationEmitter emitter = (NotificationEmitter) gc;
				emitter.addNotificationListener(listener, null, null);
				unregisterActions.add(() -> removeQuietly(emitter, listener));
			}
		}
	}

	public HeapStats snapshot()
	{
		MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
		return new HeapStats(heap.getUsed(), heap.getCommitted(), heap.getMax(),
			statistics.afterGc(),
			statistics.pauseStats(System.currentTimeMillis()),
			collectorNames);
	}

	public static long usedNow()
	{
		return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
	}

	public void reset()
	{
		statistics.reset(System.currentTimeMillis());
	}

	@Override
	public synchronized void close()
	{
		unregisterActions.forEach(Runnable::run);
		unregisterActions.clear();
	}

	static boolean isStopTheWorld(String gcName, String gcAction)
	{
		String s = (gcName + " " + gcAction).toLowerCase(Locale.ROOT);
		return !s.contains("concurrent") && !s.contains("cycles");
	}

	private void onNotification(Notification notification, Object handback)
	{
		if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType()))
		{
			return;
		}
		GarbageCollectionNotificationInfo info =
			GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData());
		if (isStopTheWorld(info.getGcName(), info.getGcAction()))
		{
			GcInfo gc = info.getGcInfo();
			statistics.recordPause(System.currentTimeMillis(), gc.getDuration(), heapUsedAfter(gc));
		}
	}

	private long heapUsedAfter(GcInfo gc)
	{
		return gc.getMemoryUsageAfterGc().entrySet().stream()
			.filter(e -> heapPools.contains(e.getKey()))
			.mapToLong(e -> e.getValue().getUsed())
			.sum();
	}

	private static void removeQuietly(NotificationEmitter emitter, NotificationListener listener)
	{
		try
		{
			emitter.removeNotificationListener(listener);
		}
		catch (ListenerNotFoundException ignored)
		{
			// Already gone; nothing to undo.
		}
	}
}
