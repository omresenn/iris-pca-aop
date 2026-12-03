package com.grupodevi.irispca;

import com.grupodevi.irispca.metrics.PerformanceMetricsCollector;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.PcaResult;
import com.grupodevi.irispca.service.DataLoaderService;
import com.grupodevi.irispca.service.DataPreprocessingService;
import com.grupodevi.irispca.service.PcaAnalysisService;
import com.grupodevi.irispca.service.VisualizationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class VisualizationServiceTest {

    @Autowired
    private DataLoaderService dataLoaderService;

    @Autowired
    private DataPreprocessingService preprocessingService;

    @Autowired
    private PcaAnalysisService pcaAnalysisService;

    @Autowired
    private VisualizationService visualizationService;

    @Autowired
    private PerformanceMetricsCollector metricsCollector;

    @Test
    void shouldExportAllPcaAndAopChartsAsPng(@TempDir Path tempDir) throws Exception {
        IrisDataset dataset = dataLoaderService.loadDataset("data/iris.csv");
        double[][] standardized = preprocessingService.standardize(dataset);
        PcaResult pcaResult = pcaAnalysisService.applyPca(
                standardized,
                dataset.getFeatureNames(),
                dataset.getSpeciesLabels(),
                2
        );

        List<Path> charts = visualizationService.generatePcaCharts(pcaResult, tempDir);
        assertEquals(3, charts.size());
        for (Path chart : charts) {
            assertTrue(Files.exists(chart), "Grafik olusturulamadi: " + chart);
            assertTrue(Files.size(chart) > 1000, "Grafik dosyasi bos: " + chart);
        }

        Path perfChart = visualizationService.generatePerformanceChart(
                metricsCollector.getSummaries(),
                tempDir.resolve("04_aop_performance_chart.png")
        );
        assertTrue(Files.exists(perfChart));
        assertTrue(Files.size(perfChart) > 1000);
    }
}
