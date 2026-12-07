package com.allocprofiler.memory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.stream.Stream;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;
import lombok.extern.slf4j.Slf4j;

/**
 * Records JFR allocation events and credits their bytes to plugins, per
 * allocating thread.
 *
 * <p>Live JFR streaming needs Java 14, and RuneLite compiles for Java 11, so
 * this uses short back-to-back recordings instead. Each call to
 * {@link #collect()} ends the current recording, starts the next and reads
 * the ended one from a temporary file. The two overlap for a moment, so each
 * recording only counts events from its own slice of time.
 *
 * <p>Uses the per-TLAB events rather than {@code jdk.ObjectAllocationSample}.
 * The latter gives each sample every byte the thread allocated since the last
 * sample, so on a shared thread one plugin making large arrays absorbs other
 * plugins' bytes. In testing that skewed a true 16:1 split to around 4000:1.
 */
@Slf4j
final class AllocationSampler implements AutoCloseable
{
	/** Thread id used for events that carry no Java thread. */
	static final long NO_THREAD = -1;

	private static final String IN_NEW_TLAB = "jdk.ObjectAllocationInNewTLAB";
	private static final String OUTSIDE_TLAB = "jdk.ObjectAllocationOutsideTLAB";

	private final StackAttributor attributor;
	private final AllocationLedger ledger = new AllocationLedger();
	private Path folder;
	private Recording current;
	private Instant currentFrom;
	private long files;

	AllocationSampler(PackageOwners owners)
	{
		this.attributor = new StackAttributor(owners);
	}

	synchronized void start() throws IOException
	{
		if (current != null)
		{
			return;
		}
		folder = Files.createTempDirectory("alloc-profiler");
		currentFrom = Instant.now();
		current = newRecording();
	}

	/** Ends the current recording, starts the next, and credits the ended one's events. */
	synchronized void collect()
	{
		if (current == null)
		{
			return;
		}
		Recording ended = current;
		Instant from = currentFrom;
		current = newRecording();
		Instant switchedAt = Instant.now();
		currentFrom = switchedAt;
		ended.stop();
		credit(ended, from, switchedAt);
	}

	/** Cumulative sampled totals since the last reset: thread id to owner to totals. */
	Map<Long, Map<String, AllocationTotals>> totalsByThread()
	{
		return ledger.snapshot();
	}

	void reset()
	{
		ledger.clear();
	}

	@Override
	public synchronized void close()
	{
		if (current != null)
		{
			current.close();
			current = null;
		}
		if (folder != null)
		{
			deleteQuietly(folder);
			folder = null;
		}
	}

	private void credit(Recording ended, Instant from, Instant to)
	{
		Path file = folder.resolve("slice-" + files++ + ".jfr");
		try
		{
			ended.dump(file);
			try (RecordingFile events = new RecordingFile(file))
			{
				while (events.hasMoreEvents())
				{
					record(events.readEvent(), from, to);
				}
			}
		}
		catch (IOException ex)
		{
			log.warn("Could not read allocation recording", ex);
		}
		finally
		{
			ended.close();
			deleteQuietly(file);
		}
	}

	private void record(RecordedEvent event, Instant from, Instant to)
	{
		Instant at = event.getStartTime();
		if (at.isBefore(from) || !at.isBefore(to))
		{
			return;
		}
		// A new-TLAB event stands for the whole TLAB it opened; an
		// outside-TLAB event is one exact allocation.
		String type = event.getEventType().getName();
		long bytes;
		if (IN_NEW_TLAB.equals(type))
		{
			bytes = event.getLong("tlabSize");
		}
		else if (OUTSIDE_TLAB.equals(type))
		{
			bytes = event.getLong("allocationSize");
		}
		else
		{
			return;
		}
		ledger.credit(threadId(event), attributor.attribute(event.getStackTrace()), bytes);
	}

	private static Recording newRecording()
	{
		Recording recording = new Recording();
		recording.enable(IN_NEW_TLAB).withStackTrace();
		recording.enable(OUTSIDE_TLAB).withStackTrace();
		recording.setToDisk(true);
		recording.start();
		return recording;
	}

	private static long threadId(RecordedEvent event)
	{
		RecordedThread thread = event.getThread();
		return thread == null ? NO_THREAD : thread.getJavaThreadId();
	}

	private static void deleteQuietly(Path path)
	{
		try
		{
			if (Files.isDirectory(path))
			{
				try (Stream<Path> entries = Files.list(path))
				{
					entries.forEach(AllocationSampler::deleteQuietly);
				}
			}
			Files.deleteIfExists(path);
		}
		catch (IOException ex)
		{
			log.debug("Could not delete {}", path, ex);
		}
	}
}
