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
package com.memoryinspector.memory.model;

import lombok.Value;

@Value
public class Growth
{
	public static final int MIN_POINTS = 3;
	private static final double STEADY_FIT = 0.7;
	public static final double MIN_GROWTH_MB_PER_HOUR = 1.0;

	double mbPerHour;
	double steadiness;
	int points;

	public static Growth none()
	{
		return new Growth(0, 0, 0);
	}

	public static Growth fit(double[] hours, double[] mb)
	{
		int n = hours.length;
		if (n < 2)
		{
			return new Growth(0, 0, n);
		}
		double meanX = 0;
		double meanY = 0;
		for (int i = 0; i < n; i++)
		{
			meanX += hours[i] / n;
			meanY += mb[i] / n;
		}
		double sxx = 0;
		double sxy = 0;
		double syy = 0;
		for (int i = 0; i < n; i++)
		{
			double dx = hours[i] - meanX;
			double dy = mb[i] - meanY;
			sxx += dx * dx;
			sxy += dx * dy;
			syy += dy * dy;
		}
		double slope = sxx > 0 ? sxy / sxx : 0;
		double fit = sxx > 0 && syy > 0 ? sxy * sxy / (sxx * syy) : 0;
		return new Growth(slope, fit, n);
	}

	public boolean isGrowing()
	{
		return points >= MIN_POINTS && mbPerHour >= MIN_GROWTH_MB_PER_HOUR;
	}

	public boolean isSteady()
	{
		return isGrowing() && steadiness >= STEADY_FIT;
	}
}
