package com.allocprofiler.memory;

import java.nio.file.Path;
import lombok.Value;

/**
 * A heap dump that was written: where, how big, and how long the client
 * was paused for it.
 */
@Value
class HeapDump
{
	Path file;
	long bytes;
	long pauseMillis;
	boolean automatic;
}
