package com.allocprofiler.memory;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Optional;

/**
 * Exact bytes allocated by each thread, as counted by the JVM itself.
 * An interface so tests can supply known figures.
 */
interface ThreadAllocationCounter
{
	/**
	 * Bytes each thread has allocated since it started, in the same order as
	 * the ids given; -1 for a thread that has ended.
	 */
	long[] allocatedBytes(long[] threadIds);

	/** Ids of every live thread. */
	long[] liveThreadIds();

	/** The JVM's own counter, or empty if this JVM can't count per-thread allocation. */
	static Optional<ThreadAllocationCounter> fromJvm()
	{
		ThreadMXBean threads = ManagementFactory.getThreadMXBean();
		if (!(threads instanceof com.sun.management.ThreadMXBean))
		{
			return Optional.empty();
		}
		com.sun.management.ThreadMXBean bean = (com.sun.management.ThreadMXBean) threads;
		if (!bean.isThreadAllocatedMemorySupported())
		{
			return Optional.empty();
		}
		if (!bean.isThreadAllocatedMemoryEnabled())
		{
			bean.setThreadAllocatedMemoryEnabled(true);
		}
		return Optional.of(new ThreadAllocationCounter()
		{
			@Override
			public long[] allocatedBytes(long[] threadIds)
			{
				return bean.getThreadAllocatedBytes(threadIds);
			}

			@Override
			public long[] liveThreadIds()
			{
				return bean.getAllThreadIds();
			}
		});
	}
}
