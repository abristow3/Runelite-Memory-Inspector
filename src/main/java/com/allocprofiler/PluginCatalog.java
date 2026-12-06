package com.allocprofiler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;

final class PluginCatalog
{
    static final String SELF_ROW = "Allocation Profiler (self)";

    private final PluginManager pluginManager;
    private final Map<String, String> rowNameByPackage = new HashMap<>();
    private final Map<String, List<Plugin>> pluginsByRowName = new HashMap<>();

    PluginCatalog(PluginManager pluginManager, Plugin self)
    {
        this.pluginManager = pluginManager;
        groupByPackage(pluginManager, self).forEach((pkg, plugins) ->
        {
            String rowName = rowName(plugins);
            rowNameByPackage.put(pkg, rowName);
            pluginsByRowName.put(rowName, plugins);
        });
        rowNameByPackage.put(self.getClass().getPackageName(), SELF_ROW);
    }

    Map<String, String> rowNameByPackage()
    {
        return Map.copyOf(rowNameByPackage);
    }

    boolean isShown(String rowName)
    {
        List<Plugin> plugins = pluginsByRowName.get(rowName);
        return plugins == null || plugins.stream().anyMatch(pluginManager::isPluginEnabled);
    }

    int enabledPluginCount()
    {
        return (int) pluginManager.getPlugins().stream().filter(pluginManager::isPluginEnabled).count();
    }

    private static Map<String, List<Plugin>> groupByPackage(PluginManager pluginManager, Plugin self)
    {
        Map<String, List<Plugin>> byPackage = new HashMap<>();
        for (Plugin p : pluginManager.getPlugins())
        {
            if (p != self)
            {
                byPackage.computeIfAbsent(p.getClass().getPackageName(), k -> new ArrayList<>()).add(p);
            }
        }
        return byPackage;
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
