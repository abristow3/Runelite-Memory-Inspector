package com.allocprofiler.rates;

public record PluginRates(
        String name,
        double nowMbs,
        double avgMbs,
        double peakMbs,
        double sessionMbs,
        double totalMb,
        double sharePct,
        long samples)
{
    public static final int LOW_CONFIDENCE_SAMPLES = 5;

    public boolean isLowConfidence()
    {
        return samples < LOW_CONFIDENCE_SAMPLES;
    }
}
