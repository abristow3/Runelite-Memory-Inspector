package com.allocprofiler.memory;

import lombok.Value;

/**
 * One owner's allocation figures at one tick. Rates are MB/s.
 */
@Value
class PluginRates
{
    /** Below this many credited events, an owner's figures are rough. */
    static final int LOW_CONFIDENCE_SAMPLES = 5;

    /**
     * Systematic error in how a shared thread is split between plugins, on
     * top of sampling noise. The worst case measured in synthetic tests with
     * 64k TLABs; with default TLABs it can be far larger (30% was seen).
     */
    static final double SPLIT_BIAS_PCT = 2.0;

    String name;
    /** Rate over the last tick (five seconds). */
    double nowMbs;
    /** Rate over the last 20 seconds. */
    double avgMbs;
    /** Highest 5-second rate since reset. */
    double peakMbs;
    /** Total divided by session length. */
    double sessionMbs;
    double totalMb;
    /** This owner's share of all allocation since reset. */
    double sharePct;
    /** JFR events credited; see {@link #isLowConfidence()}. */
    long samples;

    boolean isLowConfidence()
    {
        return samples < LOW_CONFIDENCE_SAMPLES;
    }

    /**
     * Typical error in this owner's share, in percent of its own value:
     * sampling noise, which shrinks as 1/sqrt(samples). Infinite with no samples.
     */
    double typicalErrorPct()
    {
        return samples > 0 ? 100.0 / Math.sqrt(samples) : Double.POSITIVE_INFINITY;
    }

    /** Largest plausible error, in percent: twice the noise plus the split bias. */
    double worstErrorPct()
    {
        return 2 * typicalErrorPct() + SPLIT_BIAS_PCT;
    }
}