package com.allocprofiler.memory;

import java.util.Optional;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;

/**
 * Decides which plugin an allocation belongs to: the plugin whose package
 * owns the innermost frame of the allocating stack.
 */
final class StackAttributor
{
	static final String UNATTRIBUTED = "(client / unattributed)";

	private final PackageOwners owners;

	StackAttributor(PackageOwners owners)
	{
		this.owners = owners;
	}

	/** Walks from the innermost frame outward and returns the first plugin found. */
	String attribute(RecordedStackTrace trace)
	{
		if (trace == null)
		{
			return UNATTRIBUTED;
		}
		for (RecordedFrame frame : trace.getFrames())
		{
			Optional<String> owner = declaringClass(frame).flatMap(owners::ownerOf);
			if (owner.isPresent())
			{
				return owner.get();
			}
		}
		return UNATTRIBUTED;
	}

	private static Optional<String> declaringClass(RecordedFrame frame)
	{
		RecordedMethod method = frame.getMethod();
		if (method == null)
		{
			return Optional.empty();
		}
		RecordedClass type = method.getType();
		return type == null ? Optional.empty() : Optional.of(type.getName());
	}
}
