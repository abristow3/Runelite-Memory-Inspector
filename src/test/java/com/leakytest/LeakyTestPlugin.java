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
package com.leakytest;

import com.google.inject.Inject;
import com.google.inject.Provides;
import java.awt.image.BufferedImage;
import java.lang.ref.WeakReference;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.RuneLiteObject;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@Slf4j
@PluginDescriptor(
		name = "Leaky Test Plugin",
		description = "Deliberately leaks memory, to test the Memory Inspector",
		developerPlugin = true,
		enabledByDefault = false
)
public class LeakyTestPlugin extends Plugin
{
	static final int TICK_SECONDS = 10;
	// each LeakedRecord and each 100 char String with its byte array is 144 bytes
	//  64-bit JVM with compressed pointers and compact strings
	static final int ITEM_BYTES = 144;
	// a HashMap entry: Node 32 + Integer 16 + 100 char String 144 (plus a few % for the table)
	static final int MAP_ENTRY_BYTES = 192;
	// a 64x64 ARGB image: 16 KB of pixels plus its raster, sample model and buffer objects
	static final int IMAGE_SIZE = 64;
	static final int IMAGE_BYTES = 16_830;
	private static final double TICKS_PER_HOUR = 3600.0 / TICK_SECONDS;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private LeakyTestConfig config;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private EventBus eventBus;

	private List<LeakedRecord> records = new ArrayList<>();
	private List<String> strings = new ArrayList<>();
	private List<NPC> npcs = new ArrayList<>();
	private List<RuneLiteObject> objects = new ArrayList<>();
	private Map<Integer, String> mapCache = new HashMap<>();
	private List<BufferedImage> images = new ArrayList<>();
	// weak, so the event bus is the only thing really holding the listeners
	private List<WeakReference<LeakedListener>> listeners = new ArrayList<>();
	private boolean leaking;
	private ScheduledFuture<?> task;
	private ScheduledFuture<?> stopTask;
	private long counter;

	@Provides
	LeakyTestConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(LeakyTestConfig.class);
	}

	@Override
	protected void startUp()
	{
		counter = 0;
		leaking = false;
		// first batch is leaked exactly at the start time then doing one every tick
		long startSeconds = TimeUnit.MINUTES.toSeconds(config.startAfterMinutes());
		task = executor.scheduleAtFixedRate(this::leak, startSeconds, TICK_SECONDS, TimeUnit.SECONDS);
		if (config.stopAfterMinutes() > 0)
		{
			stopTask = executor.schedule(this::stopLeaking, config.stopAfterMinutes(), TimeUnit.MINUTES);
		}
	}

	@Override
	protected void shutDown()
	{
		task.cancel(false);
		if (stopTask != null)
		{
			stopTask.cancel(false);
			stopTask = null;
		}
		release();
	}

	private void stopLeaking()
	{
		task.cancel(false);
		release();
		log.info("Leaky Test Plugin stopped leaking and freed its memory at {}", Instant.now());
	}

	@Subscribe
	public synchronized void onNpcSpawned(NpcSpawned event)
	{
		// the classic plugin leak: keep every NPC seen and never let go of it on despawn
		if (leaking && config.leakNpcs())
		{
			npcs.add(event.getNpc());
		}
	}

	private static int itemsPerTick(int mbPerHour, int itemBytes)
	{
		return (int) Math.round(mbPerHour * 1024.0 * 1024.0 / TICKS_PER_HOUR / itemBytes);
	}

	private synchronized void leak()
	{
		if (!leaking)
		{
			leaking = true;
			log.info("Leaky Test Plugin started leaking at {}", Instant.now());
		}
		// settings are read each tick, so changes take effect within 10 seconds
		if (config.leakRecords())
		{
			for (int i = itemsPerTick(config.recordsMbPerHour(), ITEM_BYTES); i > 0; i--)
			{
				records.add(new LeakedRecord(counter++));
			}
		}
		if (config.leakStrings())
		{
			for (int i = itemsPerTick(config.stringsMbPerHour(), ITEM_BYTES); i > 0; i--)
			{
				strings.add(String.format("%0100d", counter++));
			}
		}
		if (config.leakMap())
		{
			for (int i = itemsPerTick(config.mapMbPerHour(), MAP_ENTRY_BYTES); i > 0; i--)
			{
				mapCache.put(1_000_000 + mapCache.size(), String.format("%0100d", counter++));
			}
		}
		if (config.leakImages())
		{
			for (int i = itemsPerTick(config.imagesMbPerHour(), IMAGE_BYTES); i > 0; i--)
			{
				images.add(new BufferedImage(IMAGE_SIZE, IMAGE_SIZE, BufferedImage.TYPE_INT_ARGB));
			}
		}
		if (config.leakListeners())
		{
			for (int i = config.listenersPerTick(); i > 0; i--)
			{
				LeakedListener listener = new LeakedListener(String.format("%0100d", counter++));
				eventBus.register(listener);
				listeners.add(new WeakReference<>(listener));
			}
		}
		if (config.leakRuneLiteObjects())
		{
			// created by the plugin through the client API, on the client thread like real plugins do
			clientThread.invoke(this::createObjects);
		}
	}

	private synchronized void createObjects()
	{
		if (!leaking)
		{
			return;
		}
		for (int i = config.runeLiteObjectsPerTick(); i > 0; i--)
		{
			objects.add(client.createRuneLiteObject());
		}
	}

	private synchronized void release()
	{
		if (!npcs.isEmpty() || !objects.isEmpty() || !listeners.isEmpty())
		{
			log.info("Leaky Test Plugin released {} NPCs, {} RuneLite objects and {} listeners", npcs.size(),
					objects.size(), listeners.size());
		}
		for (WeakReference<LeakedListener> ref : listeners)
		{
			LeakedListener listener = ref.get();
			if (listener != null)
			{
				eventBus.unregister(listener);
			}
		}
		leaking = false;
		// new lists rather than clearing, which would keep the large backing arrays.
		records = new ArrayList<>();
		strings = new ArrayList<>();
		npcs = new ArrayList<>();
		objects = new ArrayList<>();
		mapCache = new HashMap<>();
		images = new ArrayList<>();
		listeners = new ArrayList<>();
	}
}