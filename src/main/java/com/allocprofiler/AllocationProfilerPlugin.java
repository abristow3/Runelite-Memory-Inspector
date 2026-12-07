package com.allocprofiler;

import com.allocprofiler.memory.MemoryInspector;
import com.google.inject.Inject;
import com.google.inject.Provider;
import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;

/**
 * Stand-in for the developer tools: a sidebar button that opens and closes
 * the Memory Inspector window. In core, the inspector would instead be a
 * button in the developer tools panel.
 */
@PluginDescriptor(
        name = "Memory Inspector",
        description = "Shows which plugins hold growing amounts of memory, and which allocate the most",
        tags = {"memory", "profiler", "developer", "leak"},
        developerPlugin = true
)
public class AllocationProfilerPlugin extends Plugin
{
    @Inject
    private ClientToolbar clientToolbar;

    @Inject
    private Provider<MemoryInspector> inspectorProvider;

    private MemoryInspector inspector;
    private NavigationButton navButton;

    @Provides
    AllocationProfilerConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(AllocationProfilerConfig.class);
    }

    @Override
    protected void startUp()
    {
        // Created here, on the Swing EDT, rather than when the plugin is loaded.
        inspector = inspectorProvider.get();
        navButton = NavigationButton.builder()
                .tooltip("Memory Inspector")
                .icon(icon())
                .priority(99)
                .onClick(inspector::toggle)
                .build();
        clientToolbar.addNavigation(navButton);
    }

    @Override
    protected void shutDown()
    {
        inspector.close();
        clientToolbar.removeNavigation(navButton);
        navButton = null;
    }

    private static BufferedImage icon()
    {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0x4CAF50));
        g.fillRect(2, 9, 3, 6);
        g.fillRect(7, 5, 3, 10);
        g.fillRect(12, 1, 3, 14);
        g.dispose();
        return img;
    }
}