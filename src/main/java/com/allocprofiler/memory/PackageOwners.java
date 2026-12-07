package com.allocprofiler.memory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Maps a class to the plugin that owns it, by package. Shared by the
 * allocation side (stack frames) and the memory side (histogram classes).
 */
final class PackageOwners
{
	/** Package prefix ("a.b.c.") to display name, longest prefixes first. */
	private final List<Map.Entry<String, String>> prefixes;
	/** Class name to owner. Saves re-matching the same classes. */
	private final Map<String, Optional<String>> cache = new ConcurrentHashMap<>();

	/**
	 * @param packageToName package name to display name
	 */
	PackageOwners(Map<String, String> packageToName)
	{
		List<Map.Entry<String, String>> list = new ArrayList<>();
		packageToName.forEach((pkg, name) -> list.add(Map.entry(pkg + ".", name)));
		list.sort(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed());
		this.prefixes = List.copyOf(list);
	}

	/** The owner of this class, or empty if it belongs to no plugin. */
	Optional<String> ownerOf(String className)
	{
		return cache.computeIfAbsent(className, this::match);
	}

	private Optional<String> match(String className)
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
}
