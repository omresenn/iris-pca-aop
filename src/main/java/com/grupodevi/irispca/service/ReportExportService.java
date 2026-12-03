package com.grupodevi.irispca.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.grupodevi.irispca.aspect.annotation.AuditLog;
import com.grupodevi.irispca.aspect.annotation.HandlePipelineError;
import com.grupodevi.irispca.aspect.annotation.MeasurePerformance;
import com.grupodevi.irispca.metrics.MethodMetricSummary;
import com.grupodevi.irispca.metrics.PerformanceMetricsCollector;
import com.grupodevi.irispca.model.DatasetProfile;
import com.grupodevi.irispca.model.FeatureStats;
import com.grupodevi.irispca.model.PcaResult;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * AOP performans metriklerini (JSON/CSV) ve Iris PCA analiz raporunu (HTML) disa aktarir.
 */
@Service
public class ReportExportService {

    private final ObjectMapper objectMapper;

    public ReportExportService() {
        this.objectMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    @AuditLog(stepName = "Metrik ve Rapor Disa Aktarimi")
    @MeasurePerformance(operation = "Rapor ve Metrik Kaydi")
    @HandlePipelineError(stage = "Rapor Disa Aktarimi")
    public void exportAll(DatasetProfile profile,
                          PcaResult pcaResult,
                          PerformanceMetricsCollector collector,
                          Path outputDir) throws IOException {
        Path metricsDir = outputDir.resolve("metrics");
        Files.createDirectories(metricsDir);

        exportMetricsJson(collector, metricsDir.resolve("aop_performance_metrics.json"));
        exportMetricsCsv(collector.getSummaries(), metricsDir.resolve("aop_performance_metrics.csv"));
        exportHtmlReport(profile, pcaResult, collector, outputDir.resolve("iris_pca_report.html"));
    }

    private void exportMetricsJson(PerformanceMetricsCollector collector, Path target) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("totalCalls", collector.getTotalCalls());
        payload.put("totalFailures", collector.getTotalFailures());
        payload.put("totalExecutionMs", collector.getTotalExecutionMs());
        payload.put("methods", collector.getSummaries());
        payload.put("recordedErrors", collector.getRecordedErrors());

        objectMapper.writeValue(target.toFile(), payload);
    }

    private void exportMetricsCsv(List<MethodMetricSummary> summaries, Path target) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("method,operation,calls,success,failures,total_ms,min_ms,max_ms,avg_ms,last_mem_delta_kb\n");
        for (MethodMetricSummary m : summaries) {
            sb.append(String.format(Locale.US,
                    "%s,%s,%d,%d,%d,%.4f,%.4f,%.4f,%.4f,%d%n",
                    escapeCsv(m.methodSignature()),
                    escapeCsv(m.operationName()),
                    m.callCount(),
                    m.successCount(),
                    m.failureCount(),
                    m.totalMs(),
                    m.minMs(),
                    m.maxMs(),
                    m.avgMs(),
                    m.lastMemoryDeltaKb()));
        }
        Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
    }

    private void exportHtmlReport(DatasetProfile profile,
                                  PcaResult pcaResult,
                                  PerformanceMetricsCollector collector,
                                  Path target) throws IOException {
        StringBuilder html = new StringBuilder();
        html.append("""
                <!DOCTYPE html>
                <html lang="tr">
                <head>
                    <meta charset="UTF-8">
                    <title>Iris PCA &amp; Spring AOP Analiz Raporu</title>
                    <style>
                        body { font-family: 'Segoe UI', Arial, sans-serif; margin: 32px auto; max-width: 1120px; color: #1f2937; line-height: 1.5; }
                        h1, h2 { color: #0f172a; border-bottom: 2px solid #e2e8f0; padding-bottom: 6px; }
                        table { border-collapse: collapse; width: 100%; margin: 16px 0 28px 0; font-size: 14px; }
                        th, td { border: 1px solid #cbd5e1; padding: 8px 12px; text-align: left; }
                        th { background: #f1f5f9; font-weight: 600; }
                        .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 20px; }
                        .card { border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px; background: #fff; }
                        img { max-width: 100%; height: auto; border-radius: 4px; }
                        .kpi { display: flex; gap: 16px; margin-bottom: 24px; }
                        .kpi-box { flex: 1; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px; }
                        .kpi-val { font-size: 22px; font-weight: 700; color: #2563eb; }
                    </style>
                </head>
                <body>
                    <h1>Iris Veri Seti PCA &amp; Spring AOP Performans Raporu</h1>
                    <div class="kpi">
                """);

        html.append(kpiBox("Toplam Gozlem", String.valueOf(profile.totalSamples())));
        html.append(kpiBox("Ozellik / Sinif", profile.featureCount() + " / " + profile.speciesDistribution().size()));
        html.append(kpiBox("PC1+PC2 Aciklanan Varyans",
                String.format(Locale.US, "%.2f%%", pcaResult.cumulativeVarianceRatio()[pcaResult.nComponents() - 1] * 100.0)));
        html.append(kpiBox("AOP Metod Cagrisi / Hata",
                collector.getTotalCalls() + " / " + collector.getTotalFailures()));

        html.append("</div><h2>1. Veri Seti Tanimlayici Istatistikleri</h2><table><tr><th>Ozellik</th><th>Min</th><th>Max</th><th>Ortalama</th><th>Std. Sapma</th><th>Medyan</th></tr>");
        for (FeatureStats fs : profile.featureStats()) {
            html.append(String.format(Locale.US,
                    "<tr><td>%s</td><td>%.3f</td><td>%.3f</td><td>%.3f</td><td>%.3f</td><td>%.3f</td></tr>",
                    fs.featureName(), fs.min(), fs.max(), fs.mean(), fs.stdDev(), fs.median()));
        }

        html.append("</table><h2>2. PCA Ozdegerler ve Aciklanan Varyans</h2><table><tr><th>Bilesen</th><th>Ozdeger (Lambda)</th><th>Bireysel Varyans (%)</th><th>Kumulatif Varyans (%)</th></tr>");
        for (int i = 0; i < pcaResult.eigenvalues().length; i++) {
            html.append(String.format(Locale.US,
                    "<tr><td>PC%d</td><td>%.4f</td><td>%.2f%%</td><td>%.2f%%</td></tr>",
                    i + 1,
                    pcaResult.eigenvalues()[i],
                    pcaResult.explainedVarianceRatio()[i] * 100.0,
                    pcaResult.cumulativeVarianceRatio()[i] * 100.0));
        }

        html.append("</table><h2>3. AOP Performans Metrikleri</h2><table><tr><th>Islem</th><th>Metod</th><th>Cagri</th><th>Basari</th><th>Hata</th><th>Ortalama (ms)</th><th>Toplam (ms)</th></tr>");
        for (MethodMetricSummary m : collector.getSummaries()) {
            html.append(String.format(Locale.US,
                    "<tr><td>%s</td><td><code>%s</code></td><td>%d</td><td>%d</td><td>%d</td><td>%.3f</td><td>%.3f</td></tr>",
                    m.operationName(), m.methodSignature(), m.callCount(), m.successCount(), m.failureCount(), m.avgMs(), m.totalMs()));
        }

        html.append("""
                </table>
                <h2>4. Gorsellestirmeler</h2>
                <div class="grid">
                    <div class="card"><img src="charts/01_pca_scatter_2d.png" alt="2B PCA Scatter"></div>
                    <div class="card"><img src="charts/02_scree_explained_variance.png" alt="Scree Plot"></div>
                    <div class="card"><img src="charts/03_feature_loadings.png" alt="Feature Loadings"></div>
                    <div class="card"><img src="charts/04_aop_performance_chart.png" alt="AOP Performance"></div>
                </div>
                </body></html>
                """);

        Files.writeString(target, html.toString(), StandardCharsets.UTF_8);
    }

    private String kpiBox(String label, String value) {
        return "<div class=\"kpi-box\"><div>" + label + "</div><div class=\"kpi-val\">" + value + "</div></div>";
    }

    private String escapeCsv(String input) {
        if (input == null) {
            return "";
        }
        return input.replace(",", ";");
    }
}
