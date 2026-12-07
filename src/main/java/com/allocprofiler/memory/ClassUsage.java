package com.allocprofiler.memory;

import lombok.Value;

/**
 * One line of a class histogram: how many live objects of a class exist and
 * how many bytes they take, counting each object's own fields only.
 */
@Value
class ClassUsage
{
	String className;
	long instances;
	long bytes;
}
