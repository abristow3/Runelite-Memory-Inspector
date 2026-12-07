package com.allocprofiler.memory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;

/**
 * The plugins loaded when the inspector opened: which package belongs to
 * which row name, and whether a row's plugin is enabled. Covers built-in
 * and Plugin Hub plugins alike; plugins sharing a package are merged.
 */
final class PluginCatalog
{
	/** The inspector's own classes, so its overhead is shown rather than hidden. */
	static final String SELF_ROW = "Memory Inspector (self)";

	private final PluginManager pluginManager;
	private final Map<String, String> rowNameByPackage = new HashMap<>();
	private final Map<String, List<Plugin>> pluginsByRowName = new HashMap<>();
	private final PackageOwners owners;

	PluginCatalog(PluginManager pluginManager)
	{
		this.pluginManager = pluginManager;
		Map<String, List<Plugin>> byPackage = new HashMap<>();
		for (Plugin p : pluginManager.getPlugins())
		{
			byPackage.computeIfAbsent(p.getClass().getPackageName(), k -> new ArrayList<>()).add(p);
		}
		byPackage.forEach((pkg, plugins) ->
		{
			String rowName = rowName(plugins);
			rowNameByPackage.put(pkg, rowName);
			pluginsByRowName.put(rowName, plugins);
		});
		// More specific than the plugin's own package, so it wins the prefix match.
		rowNameByPackage.put(PluginCatalog.class.getPackageName(), SELF_ROW);
		owners = new PackageOwners(rowNameByPackage);
	}

	PackageOwners owners()
	{
		return owners;
	}

	/** Rows not tied to a plugin (unattributed, self) are always shown. */
	boolean isShown(String rowName)
	{
		List<Plugin> plugins = pluginsByRowName.get(rowName);
		return plugins == null || plugins.stream().anyMatch(pluginManager::isPluginEnabled);
	}

	int enabledPluginCount()
	{
		return (int) pluginManager.getPlugins().stream().filter(pluginManager::isPluginEnabled).count();
	}

	private static String rowName(List<Plugin> plugins)
	{
		List<String> names = new ArrayList<>();
		for (Plugin p : plugins)
		{
			PluginDescriptor d = p.getClass().getAnnotation(PluginDescriptor.class);
			names.add(d != null ? d.name() : p.getClass().getSimpleName());
		}
		return String.join(" / ", names);
	}
}
