package com.allocprofiler.memory;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.management.JMException;
import javax.management.ObjectName;

/**
 * Counts live objects per class, the same as {@code jcmd GC.class_histogram}.
 *
 * <p>The JVM forces a full collection first, so only objects still in use
 * are counted, and the whole client pauses while it runs. Sizes are each
 * object's own fields: an object's share of the arrays and strings it points
 * to is counted under those classes, not its own.
 */
final class ClassHistogram
{
	private static final String DIAGNOSTIC_COMMAND = "com.sun.management:type=DiagnosticCommand";
	/** "   1:       3001078      144041224  [I (java.base@21)" */
	private static final Pattern ROW = Pattern.compile("^\\s*\\d+:\\s+(\\d+)\\s+(\\d+)\\s+(\\S+)");

	private ClassHistogram()
	{
	}

	/** Takes a histogram of live objects. Pauses the client while it runs. */
	static List<ClassUsage> take() throws JMException
	{
		String text = (String) ManagementFactory.getPlatformMBeanServer().invoke(
			new ObjectName(DIAGNOSTIC_COMMAND), "gcClassHistogram",
			new Object[]{new String[0]}, new String[]{String[].class.getName()});
		return parse(text);
	}

	static List<ClassUsage> parse(String text)
	{
		List<ClassUsage> usage = new ArrayList<>();
		for (String line : text.split("\n"))
		{
			Matcher m = ROW.matcher(line);
			if (m.find())
			{
				usage.add(new ClassUsage(m.group(3), Long.parseLong(m.group(1)), Long.parseLong(m.group(2))));
			}
		}
		return usage;
	}

	/**
	 * The class an object array holds, so an array of a plugin's objects
	 * counts towards that plugin: "[[Lcom.x.Y;" gives "com.x.Y". Arrays of
	 * primitives give an empty string; other classes are returned as is.
	 */
	static String ownerClass(String className)
	{
		if (!className.startsWith("["))
		{
			return className;
		}
		String element = className.replaceFirst("^\\[+", "");
		return element.startsWith("L") && element.endsWith(";")
			? element.substring(1, element.length() - 1)
			: "";
	}
}
