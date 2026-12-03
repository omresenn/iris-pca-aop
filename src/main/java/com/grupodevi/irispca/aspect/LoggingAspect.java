package com.grupodevi.irispca.aspect;

import com.grupodevi.irispca.aspect.annotation.AuditLog;
import com.grupodevi.irispca.model.DatasetProfile;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.PcaResult;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collection;
import java.util.stream.Collectors;

/**
 * Pipeline islem adimlarinin giris, cikis ve hata durumlarini merkezi olarak loglar.
 */
@Aspect
@Order(1)
@Component
public class LoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(LoggingAspect.class);

    @Pointcut("@annotation(com.grupodevi.irispca.aspect.annotation.AuditLog) || within(com.grupodevi.irispca.service..*)")
    public void auditableOperations() {
    }

    @Before("auditableOperations()")
    public void logMethodEntry(JoinPoint joinPoint) {
        String label = resolveLabel(joinPoint);
        String argsSummary = summarizeArguments(joinPoint.getArgs());
        log.info("[AOP-LOG] >>> Basliyor: {} | Parametreler: [{}]", label, argsSummary);
    }

    @AfterReturning(pointcut = "auditableOperations()", returning = "result")
    public void logMethodExit(JoinPoint joinPoint, Object result) {
        String label = resolveLabel(joinPoint);
        log.info("[AOP-LOG] <<< Tamamlandi: {} | Sonuc: {}", label, summarizeValue(result));
    }

    @AfterThrowing(pointcut = "auditableOperations()", throwing = "ex")
    public void logMethodException(JoinPoint joinPoint, Throwable ex) {
        String label = resolveLabel(joinPoint);
        log.error("[AOP-LOG] !!! Hata olustu: {} | Istisna: {} - {}",
                label, ex.getClass().getSimpleName(), ex.getMessage());
    }

    private String resolveLabel(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        AuditLog annotation = signature.getMethod().getAnnotation(AuditLog.class);
        String methodShort = signature.getDeclaringType().getSimpleName() + "." + signature.getName() + "()";
        if (annotation != null && !annotation.stepName().isBlank()) {
            return annotation.stepName() + " (" + methodShort + ")";
        }
        return methodShort;
    }

    private String summarizeArguments(Object[] args) {
        if (args == null || args.length == 0) {
            return "yok";
        }
        return Arrays.stream(args)
                .map(this::summarizeValue)
                .collect(Collectors.joining(", "));
    }

    private String summarizeValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof double[][] matrix) {
            int cols = matrix.length > 0 ? matrix[0].length : 0;
            return "Matrix[" + matrix.length + "x" + cols + "]";
        }
        if (value instanceof IrisDataset dataset) {
            return "IrisDataset[samples=" + dataset.getSampleCount() + ", features=" + dataset.getFeatureCount() + "]";
        }
        if (value instanceof DatasetProfile profile) {
            return "DatasetProfile[samples=" + profile.totalSamples() + ", species=" + profile.speciesDistribution().size() + "]";
        }
        if (value instanceof PcaResult pca) {
            return "PcaResult[components=" + pca.nComponents()
                    + ", explained=" + String.format("%.2f%%", pca.cumulativeVarianceRatio()[pca.nComponents() - 1] * 100.0) + "]";
        }
        if (value instanceof Collection<?> collection) {
            return collection.getClass().getSimpleName() + "[size=" + collection.size() + "]";
        }
        return value.toString();
    }
}
