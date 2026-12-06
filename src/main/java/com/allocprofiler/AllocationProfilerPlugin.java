package com.allocprofiler;

import javax.inject.Inject;
import javax.swing.SwingUtilities;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;

@PluginDescriptor(
        name = "Allocation Profiler",
        description = "Estimates heap allocation rate per plugin using JFR",
        tags = {"memory", "profiler", "developer"},
        developerPlugin = true
)
public class AllocationProfilerPlugin extends Plugin
{
    @Inject
    private PluginManager pluginManager;

    @Inject
    private ClientToolbar clientToolbar;

    private NavigationButton navButton;
    private AllocationProfiler profiler;

    @Override
    protected void startUp()
    {
        AllocationProfilerPanel panel = new AllocationProfilerPanel(this::resetProfiler);
        navButton = NavigationButton.builder()
                .tooltip("Allocation Profiler")
                .icon(AllocationProfilerPanel.icon())
                .priority(99)
                .panel(panel)
                .build();
        clientToolbar.addNavigation(navButton);

        profiler = new AllocationProfiler(new PluginCatalog(pluginManager, this),
                snapshot -> SwingUtilities.invokeLater(() -> panel.display(snapshot)));
        profiler.start();
    }

    @Override
    protected void shutDown()
    {
        if (profiler != null)
        {
            profiler.close();
            profiler = null;
        }
        clientToolbar.removeNavigation(navButton);
        navButton = null;
    }

    private void resetProfiler()
    {
        AllocationProfiler current = profiler;
        if (current != null)
        {
            current.reset();
        }
    }
}
