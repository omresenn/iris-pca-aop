package com.grupodevi.irispca.metrics;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * AOP aspect'lerinden gelen metod calisma surelerini, bellek degisimlerini ve hata sayilarini toplar.
 */
@Component
public class PerformanceMetricsCollector {

    private static final double NANOS_TO_MILLIS = 1_000_000.0;

    private final Map<String, MutableMetric> metricsByMethod = new ConcurrentHashMap<>();
    private final List<String> recordedErrors = java.util.Collections.synchronizedList(new ArrayList<>());

    public void recordExecution(String methodSignature,
                                String operationName,
                                long durationNanos,
                                long memoryDeltaBytes,
                                boolean success,
                                String errorMessage) {
        MutableMetric metric = metricsByMethod.computeIfAbsent(
                methodSignature,
                key -> new MutableMetric(methodSignature, operationName)
        );
        metric.record(durationNanos, memoryDeltaBytes, success, errorMessage);
        if (!success && errorMessage != null) {
            recordedErrors.add(methodSignature + " -> " + errorMessage);
        }
    }

    public List<MethodMetricSummary> getSummaries() {
        return metricsByMethod.values().stream()
                .map(MutableMetric::toSummary)
                .sorted(Comparator.comparingDouble(MethodMetricSummary::totalMs).reversed())
                .toList();
    }

    public List<String> getRecordedErrors() {
        synchronized (recordedErrors) {
            return List.copyOf(recordedErrors);
        }
    }

    public long getTotalCalls() {
        return metricsByMethod.values().stream()
                .mapToLong(m -> m.callCount.get())
                .sum();
    }

    public long getTotalFailures() {
        return metricsByMethod.values().stream()
                .mapToLong(m -> m.failureCount.get())
                .sum();
    }

    public double getTotalExecutionMs() {
        return metricsByMethod.values().stream()
                .mapToLong(m -> m.totalNanos.get())
                .sum() / NANOS_TO_MILLIS;
    }

    public void reset() {
        metricsByMethod.clear();
        recordedErrors.clear();
    }

    private static final class MutableMetric {
        private final String methodSignature;
        private final String operationName;
        private final AtomicLong callCount = new AtomicLong();
        private final AtomicLong successCount = new AtomicLong();
        private final AtomicLong failureCount = new AtomicLong();
        private final AtomicLong totalNanos = new AtomicLong();
        private final AtomicLong minNanos = new AtomicLong(Long.MAX_VALUE);
        private final AtomicLong maxNanos = new AtomicLong(0);
        private volatile long lastMemoryDeltaBytes;
        private volatile String lastErrorMessage;

        private MutableMetric(String methodSignature, String operationName) {
            this.methodSignature = methodSignature;
            this.operationName = (operationName == null || operationName.isBlank()) ? methodSignature : operationName;
        }

        private void record(long durationNanos, long memoryDeltaBytes, boolean success, String errorMessage) {
            callCount.incrementAndGet();
            if (success) {
                successCount.incrementAndGet();
            } else {
                failureCount.incrementAndGet();
                lastErrorMessage = errorMessage;
            }
            totalNanos.addAndGet(durationNanos);
            minNanos.accumulateAndGet(durationNanos, Math::min);
            maxNanos.accumulateAndGet(durationNanos, Math::max);
            lastMemoryDeltaBytes = memoryDeltaBytes;
        }

        private MethodMetricSummary toSummary() {
            long calls = callCount.get();
            long total = totalNanos.get();
            long min = minNanos.get() == Long.MAX_VALUE ? 0 : minNanos.get();
            long max = maxNanos.get();
            double avg = calls == 0 ? 0.0 : (total / (double) calls) / NANOS_TO_MILLIS;

            return new MethodMetricSummary(
                    methodSignature,
                    operationName,
                    calls,
                    successCount.get(),
                    failureCount.get(),
                    total / NANOS_TO_MILLIS,
                    min / NANOS_TO_MILLIS,
                    max / NANOS_TO_MILLIS,
                    avg,
                    lastMemoryDeltaBytes / 1024,
                    lastErrorMessage
            );
        }
    }
}
