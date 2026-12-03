package com.grupodevi.irispca.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Yuklenmis Iris veri setini, ozellik isimlerini ve sinif etiketlerini kapsar.
 */
public class IrisDataset {

    public static final List<String> DEFAULT_FEATURE_NAMES = List.of(
            "sepal_length", "sepal_width", "petal_length", "petal_width"
    );

    private final List<IrisSample> samples;
    private final List<String> featureNames;
    private final int skippedRowCount;

    public IrisDataset(List<IrisSample> samples, List<String> featureNames, int skippedRowCount) {
        this.samples = samples == null ? List.of() : List.copyOf(samples);
        this.featureNames = featureNames == null ? DEFAULT_FEATURE_NAMES : List.copyOf(featureNames);
        this.skippedRowCount = skippedRowCount;
    }

    public List<IrisSample> getSamples() {
        return Collections.unmodifiableList(samples);
    }

    public List<String> getFeatureNames() {
        return Collections.unmodifiableList(featureNames);
    }

    public int getSkippedRowCount() {
        return skippedRowCount;
    }

    public int getSampleCount() {
        return samples.size();
    }

    public int getFeatureCount() {
        return featureNames.size();
    }

    public double[][] toFeatureMatrix() {
        double[][] matrix = new double[samples.size()][featureNames.size()];
        for (int i = 0; i < samples.size(); i++) {
            matrix[i] = samples.get(i).toFeatureArray();
        }
        return matrix;
    }

    public List<String> getSpeciesLabels() {
        return samples.stream().map(IrisSample::species).toList();
    }

    public Map<String, Long> getSpeciesDistribution() {
        Map<String, Long> distribution = new LinkedHashMap<>();
        for (IrisSample sample : samples) {
            distribution.merge(sample.species(), 1L, Long::sum);
        }
        return Collections.unmodifiableMap(distribution);
    }

    @Override
    public String toString() {
        return "IrisDataset[samples=" + samples.size() + ", features=" + featureNames.size() + "]";
    }
}
