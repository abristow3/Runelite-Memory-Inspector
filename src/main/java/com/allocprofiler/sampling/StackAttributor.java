package com.allocprofiler.sampling;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import jdk.jfr.consumer.RecordedClass;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;

public final class StackAttributor
{
    public static final String UNATTRIBUTED = "(client / unattributed)";

    private final List<Map.Entry<String, String>> prefixes;
    private final Map<String, Optional<String>> ownerCache = new ConcurrentHashMap<>();

    public StackAttributor(Map<String, String> packageToName)
    {
        List<Map.Entry<String, String>> list = new ArrayList<>();
        packageToName.forEach((pkg, name) -> list.add(Map.entry(pkg + ".", name)));
        list.sort(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed());
        this.prefixes = List.copyOf(list);
    }

    public String attribute(RecordedStackTrace trace)
    {
        if (trace == null)
        {
            return UNATTRIBUTED;
        }
        for (RecordedFrame frame : trace.getFrames())
        {
            Optional<String> owner = declaringClass(frame).flatMap(this::ownerOf);
            if (owner.isPresent())
            {
                return owner.get();
            }
        }
        return UNATTRIBUTED;
    }

    Optional<String> ownerOf(String className)
    {
        return ownerCache.computeIfAbsent(className, this::matchPrefix);
    }

    private Optional<String> matchPrefix(String className)
    {
        for (Map.Entry<String, String> prefix : prefixes)
        {
            if (className.startsWith(prefix.getKey()))
            {
                return Optional.of(prefix.getValue());
            }
        }
        return Optional.empty();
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
