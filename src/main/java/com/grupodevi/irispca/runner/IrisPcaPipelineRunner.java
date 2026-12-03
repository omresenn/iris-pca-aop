package com.grupodevi.irispca.runner;

import com.grupodevi.irispca.exception.DataValidationException;
import com.grupodevi.irispca.metrics.MethodMetricSummary;
import com.grupodevi.irispca.metrics.PerformanceMetricsCollector;
import com.grupodevi.irispca.model.DatasetProfile;
import com.grupodevi.irispca.model.FeatureStats;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.PcaResult;
import com.grupodevi.irispca.service.DataLoaderService;
import com.grupodevi.irispca.service.DataPreprocessingService;
import com.grupodevi.irispca.service.PcaAnalysisService;
import com.grupodevi.irispca.service.ReportExportService;
import com.grupodevi.irispca.service.VisualizationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Iris veri seti yukleme, on isleme, PCA analizi, gorsellestirme ve AOP raporlama surecini calistirir.
 */
@Component
@Profile("!test")
public class IrisPcaPipelineRunner implements CommandLineRunner {

    private final DataLoaderService dataLoaderService;
    private final DataPreprocessingService preprocessingService;
    private final PcaAnalysisService pcaAnalysisService;
    private final VisualizationService visualizationService;
    private final ReportExportService reportExportService;
    private final PerformanceMetricsCollector metricsCollector;

    @Value("${iris.dataset.path:data/iris.csv}")
    private String datasetPath;

    @Value("${iris.pca.n-components:2}")
    private int nComponents;

    @Value("${iris.output.dir:output}")
    private String outputDirPath;

    public IrisPcaPipelineRunner(DataLoaderService dataLoaderService,
                                 DataPreprocessingService preprocessingService,
                                 PcaAnalysisService pcaAnalysisService,
                                 VisualizationService visualizationService,
                                 ReportExportService reportExportService,
                                 PerformanceMetricsCollector metricsCollector) {
        this.dataLoaderService = dataLoaderService;
        this.preprocessingService = preprocessingService;
        this.pcaAnalysisService = pcaAnalysisService;
        this.visualizationService = visualizationService;
        this.reportExportService = reportExportService;
        this.metricsCollector = metricsCollector;
    }

    @Override
    public void run(String... args) throws Exception {
        Path outputDir = Path.of(outputDirPath);
        Path chartsDir = outputDir.resolve("charts");

        printBanner("IRIS VERI SETI PCA ANALIZI & SPRING AOP IZLEME SISTEMI");

        // 1. Veri setinin yuklenmesi
        IrisDataset rawDataset = dataLoaderService.loadDataset(datasetPath);

        // 2. Veri setinin kapsaminin incelenmesi
        DatasetProfile profile = preprocessingService.inspectDataset(rawDataset);
        printDatasetProfile(profile);

        // 3. On isleme (temizleme ve Z-skor standardizasyonu)
        IrisDataset cleanedDataset = preprocessingService.cleanMissingValues(rawDataset.getSamples());
        double[][] standardizedMatrix = preprocessingService.standardize(cleanedDataset);

        // 4. PCA Analizi
        PcaResult pcaResult = pcaAnalysisService.applyPca(
                standardizedMatrix,
                cleanedDataset.getFeatureNames(),
                cleanedDataset.getSpeciesLabels(),
                nComponents
        );
        printPcaSummary(pcaResult);

        // 5. PCA Sonuclarinin Gorsellestirilmesi
        List<Path> chartFiles = visualizationService.generatePcaCharts(pcaResult, chartsDir);

        // 6. AOP Veri Dogrulama ve Hata Yonetimi Gosterimi (kontrollu hatali girdi senaryosu)
        demonstrateAopValidationAndErrorHandling(standardizedMatrix, cleanedDataset);

        // 7. AOP Performans Metrikleri Grafigi ve Rapor Disa Aktarimi
        Path perfChart = visualizationService.generatePerformanceChart(
                metricsCollector.getSummaries(),
                chartsDir.resolve("04_aop_performance_chart.png")
        );
        reportExportService.exportAll(profile, pcaResult, metricsCollector, outputDir);

        printPerformanceSummary(metricsCollector);

        System.out.println("\nUretilen Dosyalar:");
        for (Path p : chartFiles) {
            System.out.println("  - Grafik: " + p.toAbsolutePath());
        }
        System.out.println("  - Grafik: " + perfChart.toAbsolutePath());
        System.out.println("  - HTML Rapor: " + outputDir.resolve("iris_pca_report.html").toAbsolutePath());
        System.out.println("  - Metrik JSON: " + outputDir.resolve("metrics/aop_performance_metrics.json").toAbsolutePath());
        System.out.println("  - Metrik CSV: " + outputDir.resolve("metrics/aop_performance_metrics.csv").toAbsolutePath());
        System.out.println("  - Log Dosyasi: " + outputDir.resolve("logs/iris-pca-aop.log").toAbsolutePath());
    }

    private void demonstrateAopValidationAndErrorHandling(double[][] standardizedMatrix, IrisDataset dataset) {
        printBanner("AOP VERI DOGRULAMA VE HATA YONETIMI TEST SENARYOLARI");
        try {
            System.out.println("Senaryo 1: Gecersiz bilesen sayisi (nComponents=10) ile PCA cagrisi yapiliyor...");
            pcaAnalysisService.applyPca(standardizedMatrix, dataset.getFeatureNames(), dataset.getSpeciesLabels(), 10);
        } catch (DataValidationException ex) {
            System.out.println("  -> Beklenen AOP Dogrulama Yakalandi [" + ex.getRuleName() + "]: " + ex.getMessage());
        }

        try {
            System.out.println("Senaryo 2: NaN iceren bozuk matris ile PCA cagrisi yapiliyor...");
            double[][] corrupted = new double[][]{{1.0, Double.NaN, 0.5, 0.2}, {0.1, 0.2, 0.3, 0.4}};
            pcaAnalysisService.applyPca(corrupted, dataset.getFeatureNames(), List.of("A", "B"), 2);
        } catch (DataValidationException ex) {
            System.out.println("  -> Beklenen AOP Dogrulama Yakalandi [" + ex.getRuleName() + "]: " + ex.getMessage());
        }
    }

    private void printDatasetProfile(DatasetProfile profile) {
        printBanner("1. VERI SETI KAPSAMI VE TANIMLAYICI ISTATISTIKLER");
        System.out.printf(Locale.US, "Toplam Gozlem: %d | Ozellik Sayisi: %d | Atlanan Satir: %d | Tekrar Eden Satir: %d%n",
                profile.totalSamples(), profile.featureCount(), profile.missingValueCount(), profile.duplicateCount());

        System.out.println("\nSinif (Tur) Dagilimi:");
        for (Map.Entry<String, Long> entry : profile.speciesDistribution().entrySet()) {
            System.out.printf(Locale.US, "  - %-18s: %d gozlem (%.1f%%)%n",
                    entry.getKey(), entry.getValue(), entry.getValue() * 100.0 / profile.totalSamples());
        }

        System.out.println("\nOzellik Bazli Istatistikler (cm):");
        System.out.printf("  %-15s %8s %8s %8s %8s %8s%n", "Ozellik", "Min", "Max", "Ort.", "Std.Sap", "Medyan");
        for (FeatureStats fs : profile.featureStats()) {
            System.out.printf(Locale.US, "  %-15s %8.3f %8.3f %8.3f %8.3f %8.3f%n",
                    fs.featureName(), fs.min(), fs.max(), fs.mean(), fs.stdDev(), fs.median());
        }

        System.out.println("\nKorelasyon Matrisi (Pearson):");
        List<String> names = profile.featureNames();
        System.out.printf("  %-15s", "");
        for (String name : names) {
            System.out.printf("%14s", name);
        }
        System.out.println();
        for (int r = 0; r < names.size(); r++) {
            System.out.printf("  %-15s", names.get(r));
            for (int c = 0; c < names.size(); c++) {
                System.out.printf(Locale.US, "%14.4f", profile.correlationMatrix()[r][c]);
            }
            System.out.println();
        }
    }

    private void printPcaSummary(PcaResult pca) {
        printBanner("2. PCA ANALIZ SONUCLARI (4 BOYUT -> " + pca.nComponents() + " BOYUT)");
        System.out.printf("  %-8s %12s %18s %20s%n", "Bilesen", "Ozdeger", "Aciklanan (%)", "Kumulatif (%)");
        for (int i = 0; i < pca.eigenvalues().length; i++) {
            System.out.printf(Locale.US, "  PC%-6d %12.4f %17.2f%% %19.2f%%%n",
                    i + 1,
                    pca.eigenvalues()[i],
                    pca.explainedVarianceRatio()[i] * 100.0,
                    pca.cumulativeVarianceRatio()[i] * 100.0);
        }

        System.out.println("\nOzellik Yukleri (Loadings / Ozvektorler):");
        System.out.printf("  %-15s %10s %10s %10s %10s%n", "Ozellik", "PC1", "PC2", "PC3", "PC4");
        for (int f = 0; f < pca.featureNames().size(); f++) {
            System.out.printf(Locale.US, "  %-15s %10.4f %10.4f %10.4f %10.4f%n",
                    pca.featureNames().get(f),
                    pca.eigenvectors()[f][0],
                    pca.eigenvectors()[f][1],
                    pca.eigenvectors()[f][2],
                    pca.eigenvectors()[f][3]);
        }

        System.out.printf(Locale.US, "%nGeri Olusturma Hatasi (Reconstruction MSE): %.6f%n", pca.reconstructionMse());
        System.out.println("Ilk 5 Gozlem PCA Projeksiyonu:");
        for (int i = 0; i < Math.min(5, pca.projectedData().length); i++) {
            System.out.printf(Locale.US, "  #%d [%-15s] -> PC1: %8.4f, PC2: %8.4f%n",
                    i + 1, pca.speciesLabels().get(i), pca.projectedData()[i][0], pca.projectedData()[i][1]);
        }
    }

    private void printPerformanceSummary(PerformanceMetricsCollector collector) {
        printBanner("3. AOP PERFORMANS METRIKLERI OZETI");
        System.out.printf(Locale.US, "Toplam Metod Cagrisi: %d | Basarisiz/Yakalanan Hata: %d | Toplam Sure: %.3f ms%n%n",
                collector.getTotalCalls(), collector.getTotalFailures(), collector.getTotalExecutionMs());

        System.out.printf("  %-26s %6s %7s %7s %10s %10s %10s%n",
                "Islem", "Cagri", "Basari", "Hata", "Ort.(ms)", "Min(ms)", "Max(ms)");
        for (MethodMetricSummary m : collector.getSummaries()) {
            System.out.printf(Locale.US, "  %-26s %6d %7d %7d %10.3f %10.3f %10.3f%n",
                    truncate(m.operationName(), 26),
                    m.callCount(),
                    m.successCount(),
                    m.failureCount(),
                    m.avgMs(),
                    m.minMs(),
                    m.maxMs());
        }
    }

    private String truncate(String s, int maxLen) {
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 3) + "...";
    }

    private void printBanner(String title) {
        System.out.println("\n================================================================================");
        System.out.println("  " + title);
        System.out.println("================================================================================");
    }
}
