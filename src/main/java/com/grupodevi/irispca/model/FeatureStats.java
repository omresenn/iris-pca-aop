package com.grupodevi.irispca.model;

/**
 * Tek bir sayisal ozellik icin tanimlayici istatistikleri tutar.
 */
public record FeatureStats(
        String featureName,
        double min,
        double max,
        double mean,
        double stdDev,
        double median
) {
}
