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
package com.memoryinspector.common.plugins;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.PluginManager;

public final class PluginCatalog
{
	private final PackageOwners owners;

	public PluginCatalog(PluginManager pluginManager)
	{
		Map<String, List<Plugin>> byPackage = new HashMap<>();
		for (Plugin p : pluginManager.getPlugins())
		{
			byPackage.computeIfAbsent(p.getClass().getPackageName(), k -> new ArrayList<>()).add(p);
		}
		Map<String, String> rowNameByPackage = new HashMap<>();
		byPackage.forEach((pkg, plugins) -> rowNameByPackage.put(pkg, rowName(plugins)));
		owners = new PackageOwners(rowNameByPackage);
	}

	public PackageOwners owners()
	{
		return owners;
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
