package com.grupodevi.irispca.service;

import com.grupodevi.irispca.aspect.annotation.AuditLog;
import com.grupodevi.irispca.aspect.annotation.HandlePipelineError;
import com.grupodevi.irispca.aspect.annotation.MeasurePerformance;
import com.grupodevi.irispca.aspect.annotation.ValidateData;
import com.grupodevi.irispca.model.DatasetProfile;
import com.grupodevi.irispca.model.FeatureStats;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.IrisSample;
import org.apache.commons.math3.stat.correlation.PearsonsCorrelation;
import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Iris veri setinin kesifsel analizini (kapsamini), eksik veri temizligini ve Z-skor standardizasyonunu yapar.
 */
@Service
public class DataPreprocessingService {

    @AuditLog(stepName = "Veri Seti Kapsam Analizi")
    @MeasurePerformance(operation = "Veri Seti Profilleme")
    @ValidateData
    @HandlePipelineError(stage = "Veri Profilleme")
    public DatasetProfile inspectDataset(IrisDataset dataset) {
        double[][] matrix = dataset.toFeatureMatrix();
        int nSamples = dataset.getSampleCount();
        int nFeatures = dataset.getFeatureCount();

        List<FeatureStats> statsList = new ArrayList<>();
        for (int col = 0; col < nFeatures; col++) {
            DescriptiveStatistics desc = new DescriptiveStatistics();
            for (int row = 0; row < nSamples; row++) {
                desc.addValue(matrix[row][col]);
            }
            statsList.add(new FeatureStats(
                    dataset.getFeatureNames().get(col),
                    desc.getMin(),
                    desc.getMax(),
                    desc.getMean(),
                    desc.getStandardDeviation(),
                    desc.getPercentile(50)
            ));
        }

        Map<String, List<IrisSample>> bySpecies = new LinkedHashMap<>();
        Set<String> seenRows = new HashSet<>();
        int duplicateCount = 0;

        for (IrisSample sample : dataset.getSamples()) {
            bySpecies.computeIfAbsent(sample.species(), k -> new ArrayList<>()).add(sample);
            String rowSignature = sample.sepalLength() + "|" + sample.sepalWidth() + "|"
                    + sample.petalLength() + "|" + sample.petalWidth() + "|" + sample.species();
            if (!seenRows.add(rowSignature)) {
                duplicateCount++;
            }
        }

        Map<String, double[]> speciesMeans = new LinkedHashMap<>();
        for (Map.Entry<String, List<IrisSample>> entry : bySpecies.entrySet()) {
            double[] sums = new double[nFeatures];
            List<IrisSample> group = entry.getValue();
            for (IrisSample s : group) {
                double[] arr = s.toFeatureArray();
                for (int c = 0; c < nFeatures; c++) {
                    sums[c] += arr[c];
                }
            }
            for (int c = 0; c < nFeatures; c++) {
                sums[c] /= group.size();
            }
            speciesMeans.put(entry.getKey(), sums);
        }

        double[][] correlationMatrix = new PearsonsCorrelation().computeCorrelationMatrix(matrix).getData();

        return new DatasetProfile(
                nSamples,
                nFeatures,
                dataset.getSkippedRowCount(),
                duplicateCount,
                dataset.getSpeciesDistribution(),
                statsList,
                speciesMeans,
                correlationMatrix,
                dataset.getFeatureNames()
        );
    }

    @AuditLog(stepName = "Eksik Veri Temizleme")
    @MeasurePerformance(operation = "On Isleme ve Temizleme")
    @ValidateData
    @HandlePipelineError(stage = "Veri Temizleme")
    public IrisDataset cleanMissingValues(List<IrisSample> rawSamples) {
        int nFeatures = IrisDataset.DEFAULT_FEATURE_NAMES.size();
        double[] colSums = new double[nFeatures];
        int[] validCounts = new int[nFeatures];

        for (IrisSample s : rawSamples) {
            double[] arr = s.toFeatureArray();
            for (int c = 0; c < nFeatures; c++) {
                if (Double.isFinite(arr[c]) && arr[c] > 0) {
                    colSums[c] += arr[c];
                    validCounts[c]++;
                }
            }
        }

        double[] colMeans = new double[nFeatures];
        for (int c = 0; c < nFeatures; c++) {
            colMeans[c] = validCounts[c] > 0 ? colSums[c] / validCounts[c] : 0.0;
        }

        List<IrisSample> cleaned = new ArrayList<>();
        int skipped = 0;
        for (IrisSample s : rawSamples) {
            if (s.species() == null || s.species().isBlank()) {
                skipped++;
                continue;
            }
            double[] arr = s.toFeatureArray();
            for (int c = 0; c < nFeatures; c++) {
                if (!Double.isFinite(arr[c]) || arr[c] <= 0) {
                    arr[c] = colMeans[c];
                }
            }
            cleaned.add(new IrisSample(s.index(), arr[0], arr[1], arr[2], arr[3], s.species().trim()));
        }
        return new IrisDataset(cleaned, IrisDataset.DEFAULT_FEATURE_NAMES, skipped);
    }

    @AuditLog(stepName = "Z-Skor Standardizasyonu")
    @MeasurePerformance(operation = "Z-Skor Standardizasyon")
    @ValidateData
    @HandlePipelineError(stage = "Veri Standardizasyonu")
    public double[][] standardize(IrisDataset dataset) {
        double[][] raw = dataset.toFeatureMatrix();
        int rows = raw.length;
        int cols = raw[0].length;
        double[][] standardized = new double[rows][cols];

        for (int c = 0; c < cols; c++) {
            double sum = 0.0;
            for (int r = 0; r < rows; r++) {
                sum += raw[r][c];
            }
            double mean = sum / rows;

            double sqDiffSum = 0.0;
            for (int r = 0; r < rows; r++) {
                double diff = raw[r][c] - mean;
                sqDiffSum += diff * diff;
            }
            double stdDev = Math.sqrt(sqDiffSum / (rows - 1));
            double safeStd = stdDev < 1e-12 ? 1.0 : stdDev;

            for (int r = 0; r < rows; r++) {
                standardized[r][c] = (raw[r][c] - mean) / safeStd;
            }
        }

        return standardized;
    }
}
