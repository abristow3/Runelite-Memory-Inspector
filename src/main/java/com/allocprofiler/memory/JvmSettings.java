package com.allocprofiler.memory;

import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.management.VMOption;
import java.lang.management.ManagementFactory;
import java.util.Optional;

/**
 * Reads JVM options that change how the figures behave, so an export records
 * the conditions it was taken under. TLAB size sets the sampling resolution.
 */
final class JvmSettings
{
	private JvmSettings()
	{
	}

	/** A JVM option's current value, e.g. "TLABSize" or "ResizeTLAB"; blank if unreadable. */
	static String option(String name)
	{
		return diagnosticBean()
				.flatMap(bean -> read(bean, name))
				.orElse("");
	}

	private static Optional<HotSpotDiagnosticMXBean> diagnosticBean()
	{
		try
		{
			return Optional.of(ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class));
		}
		catch (IllegalArgumentException ex)
		{
			return Optional.empty();
		}
	}

	private static Optional<String> read(HotSpotDiagnosticMXBean bean, String name)
	{
		try
		{
			VMOption option = bean.getVMOption(name);
			return Optional.of(option.getValue());
		}
		catch (IllegalArgumentException ex)
		{
			return Optional.empty();
		}
	}
}
