package com.grupodevi.irispca;

import com.grupodevi.irispca.exception.DataValidationException;
import com.grupodevi.irispca.metrics.MethodMetricSummary;
import com.grupodevi.irispca.metrics.PerformanceMetricsCollector;
import com.grupodevi.irispca.service.DataLoaderService;
import com.grupodevi.irispca.service.PcaAnalysisService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class AopAspectsIntegrationTest {

    @Autowired
    private DataLoaderService dataLoaderService;

    @Autowired
    private PcaAnalysisService pcaAnalysisService;

    @Autowired
    private PerformanceMetricsCollector metricsCollector;

    @BeforeEach
    void resetMetrics() {
        metricsCollector.reset();
    }

    @Test
    void shouldWrapServicesWithSpringAopProxiesAndCollectMetrics() {
        assertTrue(AopUtils.isAopProxy(dataLoaderService));
        assertTrue(AopUtils.isAopProxy(pcaAnalysisService));

        dataLoaderService.loadDataset("data/iris.csv");

        assertEquals(1, metricsCollector.getTotalCalls());
        assertEquals(0, metricsCollector.getTotalFailures());

        List<MethodMetricSummary> summaries = metricsCollector.getSummaries();
        assertFalse(summaries.isEmpty());
        assertTrue(summaries.get(0).totalMs() > 0.0);
    }

    @Test
    void shouldTriggerValidationAspectAndRecordFailureMetric() {
        double[][] validMatrix = {
                {1.0, 2.0, 3.0, 4.0},
                {2.0, 3.0, 4.0, 5.0},
                {3.0, 4.0, 5.0, 6.0}
        };

        DataValidationException invalidCompEx = assertThrows(DataValidationException.class, () ->
                pcaAnalysisService.applyPca(validMatrix, List.of("a", "b", "c", "d"), List.of("X", "Y", "Z"), 9)
        );
        assertEquals("INVALID_N_COMPONENTS", invalidCompEx.getRuleName());

        double[][] nanMatrix = {
                {1.0, Double.NaN, 3.0, 4.0},
                {2.0, 3.0, 4.0, 5.0}
        };

        DataValidationException nanEx = assertThrows(DataValidationException.class, () ->
                pcaAnalysisService.applyPca(nanMatrix, List.of("a", "b", "c", "d"), List.of("X", "Y"), 2)
        );
        assertEquals("MATRIX_NON_FINITE", nanEx.getRuleName());

        assertEquals(2, metricsCollector.getTotalCalls());
        assertEquals(2, metricsCollector.getTotalFailures());
        assertEquals(2, metricsCollector.getRecordedErrors().size());
    }
}
