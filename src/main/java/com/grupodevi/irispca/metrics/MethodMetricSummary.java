package com.grupodevi.irispca.metrics;

/**
 * Bir metodun AOP ile toplanan performans ve hata istatistiklerini ozetler.
 */
public record MethodMetricSummary(
        String methodSignature,
        String operationName,
        long callCount,
        long successCount,
        long failureCount,
        double totalMs,
        double minMs,
        double maxMs,
        double avgMs,
        long lastMemoryDeltaKb,
        String lastErrorMessage
) {
}
