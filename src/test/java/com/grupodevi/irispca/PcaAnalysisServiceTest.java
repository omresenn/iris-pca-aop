package com.grupodevi.irispca;

import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.PcaResult;
import com.grupodevi.irispca.service.DataLoaderService;
import com.grupodevi.irispca.service.DataPreprocessingService;
import com.grupodevi.irispca.service.PcaAnalysisService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class PcaAnalysisServiceTest {

    @Autowired
    private DataLoaderService dataLoaderService;

    @Autowired
    private DataPreprocessingService preprocessingService;

    @Autowired
    private PcaAnalysisService pcaAnalysisService;

    @Test
    void shouldLoadIrisAndComputeAccuratePcaProjection() {
        IrisDataset dataset = dataLoaderService.loadDataset("data/iris.csv");
        assertEquals(150, dataset.getSampleCount());
        assertEquals(4, dataset.getFeatureCount());

        double[][] standardized = preprocessingService.standardize(dataset);
        assertMeanZeroAndUnitVariance(standardized);

        PcaResult result = pcaAnalysisService.applyPca(
                standardized,
                dataset.getFeatureNames(),
                dataset.getSpeciesLabels(),
                2
        );

        assertEquals(2, result.nComponents());
        assertEquals(150, result.projectedData().length);
        assertEquals(2, result.projectedData()[0].length);

        // Standardize edilmis 4 ozellikli kovaryans matrisinin izi (ozdeger toplami) 4.0 olmalidir
        double eigSum = 0.0;
        for (double eig : result.eigenvalues()) {
            eigSum += eig;
        }
        assertEquals(4.0, eigSum, 1e-6);

        // Iris PCA literatürüne gore PC1 ~%72.96, PC1+PC2 ~%95.81 varyans aciklar
        assertEquals(0.7296, result.explainedVarianceRatio()[0], 0.005);
        assertEquals(0.9581, result.cumulativeVarianceRatio()[1], 0.005);
        assertTrue(result.reconstructionMse() < 0.05);

        // Ozvektorlerin ortonormallik kontrolu (PC1 . PC2 = 0, ||PC1|| = 1)
        double dot = 0.0;
        double norm1 = 0.0;
        for (int f = 0; f < 4; f++) {
            double v1 = result.eigenvectors()[f][0];
            double v2 = result.eigenvectors()[f][1];
            dot += v1 * v2;
            norm1 += v1 * v1;
        }
        assertEquals(1.0, norm1, 1e-6);
        assertEquals(0.0, dot, 1e-6);
    }

    private void assertMeanZeroAndUnitVariance(double[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        for (int c = 0; c < cols; c++) {
            double sum = 0.0;
            for (int r = 0; r < rows; r++) {
                sum += matrix[r][c];
            }
            double mean = sum / rows;
            assertEquals(0.0, mean, 1e-9);

            double sq = 0.0;
            for (int r = 0; r < rows; r++) {
                sq += matrix[r][c] * matrix[r][c];
            }
            double variance = sq / (rows - 1);
            assertEquals(1.0, variance, 1e-9);
        }
    }
}
