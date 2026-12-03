package com.grupodevi.irispca.model;

import java.util.List;
import java.util.Map;

/**
 * Iris veri setinin kapsadigi verileri, sinif dagilimini ve korelasyon yapisini ozetler.
 */
public record DatasetProfile(
        int totalSamples,
        int featureCount,
        int missingValueCount,
        int duplicateCount,
        Map<String, Long> speciesDistribution,
        List<FeatureStats> featureStats,
        Map<String, double[]> speciesFeatureMeans,
        double[][] correlationMatrix,
        List<String> featureNames
) {
}
