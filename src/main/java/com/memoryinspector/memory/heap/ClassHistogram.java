/*
 * Copyright (c) 2026, Alex Bristow <https://github.com/abristow3>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.memoryinspector.memory.heap;

import com.memoryinspector.memory.model.ClassUsage;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.management.JMException;
import javax.management.ObjectName;

public final class ClassHistogram
{
	private static final String DIAGNOSTIC_COMMAND = "com.sun.management:type=DiagnosticCommand";
	private static final Pattern ROW = Pattern.compile("^\\s*\\d+:\\s+(\\d+)\\s+(\\d+)\\s+(\\S+)");

	private ClassHistogram()
	{
	}

	public static List<ClassUsage> take() throws JMException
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

	public static String ownerClass(String className)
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

	public static long totalBytes(List<ClassUsage> histogram)
	{
		return histogram.stream().mapToLong(ClassUsage::getBytes).sum();
	}
}
