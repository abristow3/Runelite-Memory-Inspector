package com.allocprofiler.memory;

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

/**
 * Whole-client heap and GC figures from the JVM's monitoring beans.
 * Listens for GC notifications, so nothing is polled.
 */
final class HeapMonitor implements AutoCloseable
{
	private final Set<String> heapPools;
	private final String collectorNames;
	private final GcStatistics statistics = new GcStatistics(System.currentTimeMillis());
	private final List<Runnable> unregisterActions = new ArrayList<>();

	HeapMonitor()
	{
		heapPools = ManagementFactory.getMemoryPoolMXBeans().stream()
			.filter(pool -> pool.getType() == MemoryType.HEAP)
			.map(MemoryPoolMXBean::getName)
			.collect(Collectors.toUnmodifiableSet());
		collectorNames = ManagementFactory.getGarbageCollectorMXBeans().stream()
			.map(GarbageCollectorMXBean::getName)
			.collect(Collectors.joining(" + "));
	}

	synchronized void start()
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

	HeapStats snapshot()
	{
		MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
		return new HeapStats(heap.getUsed(), heap.getCommitted(), heap.getMax(),
			statistics.afterGc(),
			statistics.pauseStats(System.currentTimeMillis()),
			collectorNames);
	}

	/** Heap in use right now. Straight after a forced full collection, this is the live heap. */
	static long usedNow()
	{
		return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
	}

	void reset()
	{
		statistics.reset(System.currentTimeMillis());
	}

	@Override
	public synchronized void close()
	{
		unregisterActions.forEach(Runnable::run);
		unregisterActions.clear();
	}

	/**
	 * Concurrent cycles (G1 Concurrent GC, ZGC Cycles) run alongside the game.
	 * Only stop-the-world pauses freeze the client.
	 */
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
