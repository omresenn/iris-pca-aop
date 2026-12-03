package com.grupodevi.irispca.aspect;

import com.grupodevi.irispca.aspect.annotation.ValidateData;
import com.grupodevi.irispca.exception.DataValidationException;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.IrisSample;
import com.grupodevi.irispca.model.PcaResult;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Servis metodlarina giren veri seti, matris ve PCA parametrelerini calisma oncesinde dogrular.
 */
@Aspect
@Order(4)
@Component
public class ValidationAspect {

    private static final Logger log = LoggerFactory.getLogger(ValidationAspect.class);

    @Before("@annotation(validateData)")
    public void validateInputs(JoinPoint joinPoint, ValidateData validateData) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String methodName = signature.getDeclaringType().getSimpleName() + "." + signature.getName();
        Object[] args = joinPoint.getArgs();

        if (args == null || args.length == 0) {
            return;
        }

        double[][] matrixArg = null;
        Integer nComponentsArg = null;

        for (Object arg : args) {
            if (arg == null) {
                throw new DataValidationException("NULL_ARGUMENT",
                        methodName + " metoduna null arguman gonderilemez.");
            }
            if (arg instanceof String str && str.isBlank()) {
                throw new DataValidationException("BLANK_STRING",
                        methodName + " metoduna bos metin parametresi gonderilemez.");
            }
            if (arg instanceof IrisDataset dataset) {
                validateDataset(dataset, validateData.checkPositiveFeatures());
            } else if (arg instanceof double[][] matrix) {
                validateMatrix(matrix);
                matrixArg = matrix;
            } else if (arg instanceof Integer intVal) {
                nComponentsArg = intVal;
            } else if (arg instanceof PcaResult pcaResult) {
                validatePcaResult(pcaResult);
            } else if (arg instanceof List<?> list && list.isEmpty()) {
                throw new DataValidationException("EMPTY_LIST",
                        methodName + " metoduna bos liste gonderilemez.");
            }
        }

        if (nComponentsArg != null) {
            int maxFeatures = matrixArg != null && matrixArg.length > 0 ? matrixArg[0].length : 4;
            if (nComponentsArg < 1 || nComponentsArg > maxFeatures) {
                throw new DataValidationException("INVALID_N_COMPONENTS",
                        "Bilesen sayisi (nComponents=" + nComponentsArg + ") 1 ile " + maxFeatures + " arasinda olmalidir.");
            }
        }

        log.debug("[AOP-DOGRULAMA] {} parametreleri tum veri butunlugu kurallarindan gecti.", methodName);
    }

    private void validateDataset(IrisDataset dataset, boolean checkPositive) {
        if (dataset.getSampleCount() < 2) {
            throw new DataValidationException("INSUFFICIENT_SAMPLES",
                    "PCA ve istatistiksel analiz icin en az 2 gozlem gereklidir; mevcut: " + dataset.getSampleCount());
        }
        for (IrisSample sample : dataset.getSamples()) {
            if (sample.species() == null || sample.species().isBlank()) {
                throw new DataValidationException("MISSING_SPECIES_LABEL",
                        "Satir #" + sample.index() + " icin tur (species) etiketi bos.");
            }
            double[] features = sample.toFeatureArray();
            for (int col = 0; col < features.length; col++) {
                double val = features[col];
                if (Double.isNaN(val) || Double.isInfinite(val)) {
                    throw new DataValidationException("NON_FINITE_VALUE",
                            "Satir #" + sample.index() + " sutun #" + col + " gecersiz (NaN/Infinity) deger iceriyor.");
                }
                if (checkPositive && val <= 0.0) {
                    throw new DataValidationException("NON_POSITIVE_MEASUREMENT",
                            "Satir #" + sample.index() + " sutun #" + col + " pozitif olmalidir; deger=" + val);
                }
            }
        }
    }

    private void validateMatrix(double[][] matrix) {
        if (matrix.length < 2) {
            throw new DataValidationException("MATRIX_TOO_FEW_ROWS",
                    "Ozellik matrisi en az 2 satir icermelidir; mevcut: " + matrix.length);
        }
        int expectedCols = matrix[0] == null ? 0 : matrix[0].length;
        if (expectedCols < 2) {
            throw new DataValidationException("MATRIX_TOO_FEW_COLS",
                    "PCA icin en az 2 ozellik sutunu gereklidir; mevcut: " + expectedCols);
        }
        for (int r = 0; r < matrix.length; r++) {
            if (matrix[r] == null || matrix[r].length != expectedCols) {
                throw new DataValidationException("RAGGED_MATRIX",
                        "Matris satir #" + r + " sutun sayisi tutarsiz.");
            }
            for (int c = 0; c < expectedCols; c++) {
                if (Double.isNaN(matrix[r][c]) || Double.isInfinite(matrix[r][c])) {
                    throw new DataValidationException("MATRIX_NON_FINITE",
                            "Matris [" + r + "," + c + "] konumunda NaN veya Infinity degeri bulundu.");
                }
            }
        }
    }

    private void validatePcaResult(PcaResult result) {
        if (result.projectedData() == null || result.projectedData().length == 0) {
            throw new DataValidationException("EMPTY_PCA_PROJECTION",
                    "PCA projeksiyon verisi bos olamaz.");
        }
        if (result.eigenvalues() == null || result.eigenvalues().length == 0) {
            throw new DataValidationException("EMPTY_EIGENVALUES",
                    "PCA ozdeger dizisi bos olamaz.");
        }
    }
}
