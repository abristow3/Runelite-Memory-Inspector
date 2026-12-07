package com.allocprofiler.memory;

import com.sun.management.HotSpotDiagnosticMXBean;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.zip.GZIPOutputStream;

/**
 * Writes heap dumps for Eclipse Memory Analyzer or VisualVM. Only live
 * objects are written, which forces a full collection first; the client is
 * paused for the whole dump, from seconds to tens of seconds on a big heap.
 *
 * <p>The JVM can only write dumps uncompressed through its management API,
 * so compression happens afterwards, on the calling thread: it doesn't
 * lengthen the pause, but briefly needs room for both files.
 */
final class HeapDumper
{
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
	/** Room to leave on top of the expected file size. */
	private static final double SPACE_MARGIN = 1.2;
	/** Rough size of a compressed dump against the heap it came from. */
	private static final double COMPRESSED_RATIO = 0.35;

	private final Path folder;

	HeapDumper(Path folder)
	{
		this.folder = folder;
	}

	Path folder()
	{
		return folder;
	}

	/** About how big the finished dump of the current heap would be. */
	static long estimatedBytes(boolean compress)
	{
		return (long) (HeapMonitor.usedNow() * (compress ? COMPRESSED_RATIO : 1.0));
	}

	HeapDump dump(boolean compress, boolean automatic) throws IOException
	{
		Files.createDirectories(folder);
		// While compressing, the plain dump and the compressed one exist together.
		long needed = (long) (HeapMonitor.usedNow() * (compress ? 1 + COMPRESSED_RATIO : 1) * SPACE_MARGIN);
		long free = Files.getFileStore(folder).getUsableSpace();
		if (free < needed)
		{
			throw new IOException(String.format(Locale.ROOT,
				"not enough disk space: needs about %,d MB, %,d MB free", needed >> 20, free >> 20));
		}

		Path file = freeName("heap-" + LocalDateTime.now().format(STAMP));
		long start = System.nanoTime();
		ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpHeap(file.toString(), true);
		long pauseMillis = (System.nanoTime() - start) / 1_000_000;
		if (compress)
		{
			file = gzip(file);
		}
		return new HeapDump(file, Files.size(file), pauseMillis, automatic);
	}

	/** The JVM won't overwrite a dump, so a second one in the same second gets a suffix. */
	private Path freeName(String base)
	{
		Path file = folder.resolve(base + ".hprof");
		for (int n = 2; Files.exists(file) || Files.exists(file.resolveSibling(file.getFileName() + ".gz")); n++)
		{
			file = folder.resolve(base + "-" + n + ".hprof");
		}
		return file;
	}

	/** Compresses the dump next to itself and deletes the original. */
	private static Path gzip(Path file) throws IOException
	{
		Path gz = file.resolveSibling(file.getFileName() + ".gz");
		try (InputStream in = Files.newInputStream(file);
			OutputStream out = new GZIPOutputStream(Files.newOutputStream(gz), 1 << 16))
		{
			in.transferTo(out);
		}
		Files.delete(file);
		return gz;
	}
}
