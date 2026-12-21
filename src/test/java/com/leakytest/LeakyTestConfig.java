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

import net.runelite.client.config.*;

@ConfigGroup("leakytest")
public interface LeakyTestConfig extends Config
{
	@ConfigItem(
			keyName = "leakType",
			name = "Leak type",
			description = "Records are the plugin's own class, so the inspector can name it. Strings are Java's, so they show up as unattributed.",
			position = 1
	)
	default LeakType leakType()
	{
		return LeakType.BOTH;
	}

	@Range(min = 1, max = 1000)
	@ConfigItem(
			keyName = "mbPerHour",
			name = "Leak rate (MB/hour)",
			description = "How fast each selected type leaks. With both selected, each leaks at this rate.",
			position = 2
	)
	default int mbPerHour()
	{
		return 100;
	}

	@Range(max = 600)
	@Units(Units.MINUTES)
	@ConfigItem(
			keyName = "startAfterMinutes",
			name = "Start after",
			description = "Minutes after the plugin is turned on before leaking starts. 0 starts straight away.",
			position = 3
	)
	default int startAfterMinutes()
	{
		return 0;
	}

	@Range(max = 600)
	@Units(Units.MINUTES)
	@ConfigItem(
			keyName = "stopAfterMinutes",
			name = "Stop after",
			description = "Minutes after the plugin is turned on to stop leaking and free the memory. 0 never stops.",
			position = 4
	)
	default int stopAfterMinutes()
	{
		return 0;
	}
}