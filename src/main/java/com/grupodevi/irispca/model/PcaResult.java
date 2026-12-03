package com.grupodevi.irispca.model;

import java.util.List;

/**
 * Temel Bilesenler Analizi (PCA) sonuclarini ve matematiksel bilesenlerini tasir.
 */
public record PcaResult(
        int nComponents,
        double[][] standardizedMatrix,
        double[][] covarianceMatrix,
        double[] eigenvalues,
        double[][] eigenvectors,
        double[] explainedVarianceRatio,
        double[] cumulativeVarianceRatio,
        double[][] projectedData,
        double[][] reconstructedData,
        double reconstructionMse,
        List<String> featureNames,
        List<String> speciesLabels
) {
}
