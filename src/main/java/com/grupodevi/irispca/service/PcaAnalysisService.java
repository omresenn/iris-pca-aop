package com.grupodevi.irispca.service;

import com.grupodevi.irispca.aspect.annotation.AuditLog;
import com.grupodevi.irispca.aspect.annotation.HandlePipelineError;
import com.grupodevi.irispca.aspect.annotation.MeasurePerformance;
import com.grupodevi.irispca.aspect.annotation.ValidateData;
import com.grupodevi.irispca.exception.PcaComputationException;
import com.grupodevi.irispca.model.PcaResult;
import org.apache.commons.math3.linear.Array2DRowRealMatrix;
import org.apache.commons.math3.linear.EigenDecomposition;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.stat.correlation.Covariance;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Standardize edilmis ozellik matrisi uzerinde Temel Bilesenler Analizi (PCA) uygular.
 */
@Service
public class PcaAnalysisService {

    @AuditLog(stepName = "PCA Boyut Indirgeme")
    @MeasurePerformance(operation = "PCA Ozdeger Ayristirma")
    @ValidateData(checkPositiveFeatures = false)
    @HandlePipelineError(stage = "PCA Analizi")
    public PcaResult applyPca(double[][] standardizedMatrix,
                              List<String> featureNames,
                              List<String> speciesLabels,
                              int nComponents) {
        try {
            int nFeatures = standardizedMatrix[0].length;
            RealMatrix dataMatrix = new Array2DRowRealMatrix(standardizedMatrix, false);

            // 1. Kovaryans matrisini hesapla: Sigma = (1 / (n - 1)) * Z^T * Z
            RealMatrix covMatrix = new Covariance(dataMatrix).getCovarianceMatrix();
            double[][] covarianceArray = covMatrix.getData();

            // 2. Ozdeger (Eigenvalue) ve Ozvektor (Eigenvector) ayristirmasi
            EigenDecomposition eigen = new EigenDecomposition(covMatrix);
            double[] rawEigenvalues = eigen.getRealEigenvalues();

            Integer[] order = new Integer[nFeatures];
            for (int i = 0; i < nFeatures; i++) {
                order[i] = i;
            }
            Arrays.sort(order, Comparator.comparingDouble((Integer idx) -> rawEigenvalues[idx]).reversed());

            double[] sortedEigenvalues = new double[nFeatures];
            double[][] sortedEigenvectors = new double[nFeatures][nFeatures]; // [feature][component]
            double totalVariance = 0.0;

            for (int compIdx = 0; compIdx < nFeatures; compIdx++) {
                int srcIdx = order[compIdx];
                double eigVal = Math.max(0.0, rawEigenvalues[srcIdx]);
                sortedEigenvalues[compIdx] = eigVal;
                totalVariance += eigVal;

                double[] vec = eigen.getEigenvector(srcIdx).toArray();
                enforceDeterministicSign(vec);
                for (int featIdx = 0; featIdx < nFeatures; featIdx++) {
                    sortedEigenvectors[featIdx][compIdx] = vec[featIdx];
                }
            }

            if (totalVariance <= 1e-12) {
                throw new PcaComputationException("Toplam varyans sifira yakin oldugu icin PCA uygulanamadi.");
            }

            // 3. Aciklanan varyans ve kumulatif varyans oranlari
            double[] explainedVarianceRatio = new double[nFeatures];
            double[] cumulativeVarianceRatio = new double[nFeatures];
            double runningSum = 0.0;
            for (int i = 0; i < nFeatures; i++) {
                explainedVarianceRatio[i] = sortedEigenvalues[i] / totalVariance;
                runningSum += explainedVarianceRatio[i];
                cumulativeVarianceRatio[i] = runningSum;
            }

            // 4. Ilk k bilesen matrisi W_k (p x k) ve projeksiyon Y = Z * W_k (n x k)
            RealMatrix projectionWeights = new Array2DRowRealMatrix(nFeatures, nComponents);
            for (int r = 0; r < nFeatures; r++) {
                for (int c = 0; c < nComponents; c++) {
                    projectionWeights.setEntry(r, c, sortedEigenvectors[r][c]);
                }
            }
            RealMatrix projectedMatrix = dataMatrix.multiply(projectionWeights);
            double[][] projectedData = projectedMatrix.getData();

            // 5. Geri olusturma (Reconstruction): Z_hat = Y * W_k^T ve MSE hesabi
            RealMatrix reconstructedMatrix = projectedMatrix.multiply(projectionWeights.transpose());
            double[][] reconstructedData = reconstructedMatrix.getData();
            double reconstructionMse = computeMse(standardizedMatrix, reconstructedData);

            return new PcaResult(
                    nComponents,
                    standardizedMatrix,
                    covarianceArray,
                    sortedEigenvalues,
                    sortedEigenvectors,
                    explainedVarianceRatio,
                    cumulativeVarianceRatio,
                    projectedData,
                    reconstructedData,
                    reconstructionMse,
                    List.copyOf(featureNames),
                    List.copyOf(speciesLabels)
            );
        } catch (PcaComputationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new PcaComputationException("PCA hesaplamasi sirasinda beklenmeyen hata: " + ex.getMessage(), ex);
        }
    }

    /**
     * En buyuk mutlak bileseni pozitif olacak sekilde ozvektor yonunu sabitler (scikit-learn svd_flip konvansiyonu).
     */
    private void enforceDeterministicSign(double[] vector) {
        int maxIdx = 0;
        double maxAbs = 0.0;
        for (int i = 0; i < vector.length; i++) {
            double abs = Math.abs(vector[i]);
            if (abs > maxAbs) {
                maxAbs = abs;
                maxIdx = i;
            }
        }
        if (vector[maxIdx] < 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] = -vector[i];
            }
        }
    }

    private double computeMse(double[][] original, double[][] reconstructed) {
        int rows = original.length;
        int cols = original[0].length;
        double sumSq = 0.0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double diff = original[r][c] - reconstructed[r][c];
                sumSq += diff * diff;
            }
        }
        return sumSq / (rows * cols);
    }
}
