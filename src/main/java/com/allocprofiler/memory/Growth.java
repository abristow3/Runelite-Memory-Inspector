package com.allocprofiler.memory;

import lombok.Value;

/**
 * How fast something grows, from a straight-line fit through its readings,
 * and how steadily: a consistent climb points to a leak, a single jump
 * usually doesn't.
 */
@Value
class Growth
{
    /** Readings needed before a trend means anything. */
    static final int MIN_POINTS = 3;
    /** How well the line must fit (0 to 1) to count as steady. */
    static final double STEADY_FIT = 0.7;
    /**
     * Slower growth than this is treated as none: across a few snapshots, a
     * plugin holding a handful of objects can drift by bytes along a
     * near-perfect line, which is noise, not a leak.
     */
    static final double MIN_GROWTH_MB_PER_HOUR = 1.0;

    double mbPerHour;
    /** How well a straight line fits the readings, 0 (not at all) to 1 (perfectly). */
    double steadiness;
    int points;

    static Growth none()
    {
        return new Growth(0, 0, 0);
    }

    /** Least-squares fit of megabytes against hours. */
    static Growth fit(double[] hours, double[] mb)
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

    /** Growing by at least {@link #MIN_GROWTH_MB_PER_HOUR}, with enough readings to tell. */
    boolean isGrowing()
    {
        return points >= MIN_POINTS && mbPerHour >= MIN_GROWTH_MB_PER_HOUR;
    }

    /** Growing, along a fairly straight line. */
    boolean isSteady()
    {
        return isGrowing() && steadiness >= STEADY_FIT;
    }
}