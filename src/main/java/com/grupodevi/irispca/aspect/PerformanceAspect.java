package com.grupodevi.irispca.aspect;

import com.grupodevi.irispca.aspect.annotation.MeasurePerformance;
import com.grupodevi.irispca.metrics.PerformanceMetricsCollector;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Metod cagrilarinin calisma suresini (ns/ms) ve bellek degisimini @Around advice ile olcer.
 */
@Aspect
@Order(2)
@Component
public class PerformanceAspect {

    private static final Logger log = LoggerFactory.getLogger(PerformanceAspect.class);

    private final PerformanceMetricsCollector metricsCollector;

    public PerformanceAspect(PerformanceMetricsCollector metricsCollector) {
        this.metricsCollector = metricsCollector;
    }

    @Around("@annotation(measurePerformance)")
    public Object measureExecution(ProceedingJoinPoint joinPoint, MeasurePerformance measurePerformance) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String methodKey = signature.getDeclaringType().getSimpleName() + "." + signature.getName();
        String operationName = measurePerformance.operation().isBlank() ? methodKey : measurePerformance.operation();

        long usedMemoryBefore = currentUsedMemoryBytes();
        long startNanos = System.nanoTime();
        boolean success = false;
        String errorMessage = null;

        try {
            Object result = joinPoint.proceed();
            success = true;
            return result;
        } catch (Throwable ex) {
            errorMessage = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            throw ex;
        } finally {
            long durationNanos = System.nanoTime() - startNanos;
            long memoryDelta = currentUsedMemoryBytes() - usedMemoryBefore;

            metricsCollector.recordExecution(
                    methodKey,
                    operationName,
                    durationNanos,
                    memoryDelta,
                    success,
                    errorMessage
            );

            log.info("[AOP-PERF] {} | Sure: {} ms ({} ns) | Bellek degisimi: {} KB | Durum: {}",
                    operationName,
                    String.format("%.3f", durationNanos / 1_000_000.0),
                    durationNanos,
                    memoryDelta / 1024,
                    success ? "BASARILI" : "HATALI");
        }
    }

    private long currentUsedMemoryBytes() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }
}
