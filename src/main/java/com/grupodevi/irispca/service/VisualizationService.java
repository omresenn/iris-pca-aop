package com.grupodevi.irispca.service;

import com.grupodevi.irispca.aspect.annotation.AuditLog;
import com.grupodevi.irispca.aspect.annotation.HandlePipelineError;
import com.grupodevi.irispca.aspect.annotation.MeasurePerformance;
import com.grupodevi.irispca.aspect.annotation.ValidateData;
import com.grupodevi.irispca.metrics.MethodMetricSummary;
import com.grupodevi.irispca.model.PcaResult;
import org.knowm.xchart.BitmapEncoder;
import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;
import org.knowm.xchart.XYChart;
import org.knowm.xchart.XYChartBuilder;
import org.knowm.xchart.XYSeries;
import org.knowm.xchart.style.Styler;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PCA sonuclarini ve AOP performans metriklerini PNG grafiklere donusturur.
 */
@Service
public class VisualizationService {

    private static final Color[] SPECIES_COLORS = {
            new Color(31, 119, 180),
            new Color(255, 127, 14),
            new Color(44, 160, 44)
    };

    static {
        System.setProperty("java.awt.headless", "true");
    }

    @AuditLog(stepName = "PCA Grafiklerinin Uretilmesi")
    @MeasurePerformance(operation = "PCA Gorsellestirme")
    @ValidateData
    @HandlePipelineError(stage = "PCA Gorsellestirme")
    public List<Path> generatePcaCharts(PcaResult pcaResult, Path chartsDir) throws IOException {
        Files.createDirectories(chartsDir);
        List<Path> generatedFiles = new ArrayList<>();

        generatedFiles.add(saveScatterPlot(pcaResult, chartsDir.resolve("01_pca_scatter_2d.png")));
        generatedFiles.add(saveScreePlot(pcaResult, chartsDir.resolve("02_scree_explained_variance.png")));
        generatedFiles.add(saveLoadingsPlot(pcaResult, chartsDir.resolve("03_feature_loadings.png")));

        return generatedFiles;
    }

    @AuditLog(stepName = "AOP Performans Grafigi Uretimi")
    @MeasurePerformance(operation = "AOP Metrik Gorsellestirme")
    @ValidateData
    @HandlePipelineError(stage = "Performans Gorsellestirme")
    public Path generatePerformanceChart(List<MethodMetricSummary> summaries, Path outputFile) throws IOException {
        Files.createDirectories(outputFile.getParent());

        List<String> operations = new ArrayList<>();
        List<Double> avgTimesMs = new ArrayList<>();
        List<Double> totalTimesMs = new ArrayList<>();

        for (MethodMetricSummary summary : summaries) {
            operations.add(summary.operationName());
            avgTimesMs.add(summary.avgMs());
            totalTimesMs.add(summary.totalMs());
        }

        CategoryChart chart = new CategoryChartBuilder()
                .width(1050)
                .height(620)
                .title("AOP Metod Performans Analizi (Calisma Sureleri)")
                .xAxisTitle("Islem Adimi")
                .yAxisTitle("Sure (ms)")
                .build();

        chart.getStyler().setLegendPosition(Styler.LegendPosition.InsideNE);
        chart.getStyler().setXAxisLabelRotation(25);
        chart.getStyler().setPlotGridLinesVisible(true);
        chart.getStyler().setSeriesColors(new Color[]{new Color(52, 152, 219), new Color(231, 76, 60)});

        chart.addSeries("Ortalama Sure (ms)", operations, avgTimesMs);
        chart.addSeries("Toplam Sure (ms)", operations, totalTimesMs);

        BitmapEncoder.saveBitmap(chart, outputFile.toString().replace(".png", ""), BitmapEncoder.BitmapFormat.PNG);
        return outputFile;
    }

    private Path saveScatterPlot(PcaResult pcaResult, Path target) throws IOException {
        double pc1Pct = pcaResult.explainedVarianceRatio()[0] * 100.0;
        double pc2Pct = pcaResult.explainedVarianceRatio().length > 1
                ? pcaResult.explainedVarianceRatio()[1] * 100.0 : 0.0;

        XYChart chart = new XYChartBuilder()
                .width(960)
                .height(640)
                .title("Iris Veri Seti - 2B PCA Projeksiyonu (PC1 vs PC2)")
                .xAxisTitle(String.format("PC1 (Aciklanan Varyans: %.2f%%)", pc1Pct))
                .yAxisTitle(String.format("PC2 (Aciklanan Varyans: %.2f%%)", pc2Pct))
                .build();

        chart.getStyler().setDefaultSeriesRenderStyle(XYSeries.XYSeriesRenderStyle.Scatter);
        chart.getStyler().setLegendPosition(Styler.LegendPosition.InsideNE);
        chart.getStyler().setMarkerSize(9);
        chart.getStyler().setPlotGridLinesVisible(true);
        chart.getStyler().setSeriesColors(SPECIES_COLORS);

        Map<String, List<Double>> xBySpecies = new LinkedHashMap<>();
        Map<String, List<Double>> yBySpecies = new LinkedHashMap<>();

        double[][] projected = pcaResult.projectedData();
        List<String> labels = pcaResult.speciesLabels();

        for (int i = 0; i < projected.length; i++) {
            String species = labels.get(i);
            xBySpecies.computeIfAbsent(species, k -> new ArrayList<>()).add(projected[i][0]);
            double yVal = projected[i].length > 1 ? projected[i][1] : 0.0;
            yBySpecies.computeIfAbsent(species, k -> new ArrayList<>()).add(yVal);
        }

        for (String species : xBySpecies.keySet()) {
            chart.addSeries(species, xBySpecies.get(species), yBySpecies.get(species));
        }

        BitmapEncoder.saveBitmap(chart, target.toString().replace(".png", ""), BitmapEncoder.BitmapFormat.PNG);
        return target;
    }

    private Path saveScreePlot(PcaResult pcaResult, Path target) throws IOException {
        int totalComponents = pcaResult.eigenvalues().length;
        List<String> pcNames = new ArrayList<>();
        List<Double> individualPct = new ArrayList<>();
        List<Double> cumulativePct = new ArrayList<>();

        for (int i = 0; i < totalComponents; i++) {
            pcNames.add("PC" + (i + 1));
            individualPct.add(pcaResult.explainedVarianceRatio()[i] * 100.0);
            cumulativePct.add(pcaResult.cumulativeVarianceRatio()[i] * 100.0);
        }

        CategoryChart chart = new CategoryChartBuilder()
                .width(960)
                .height(640)
                .title("PCA Scree Plot - Bireysel ve Kumulatif Aciklanan Varyans (%)")
                .xAxisTitle("Temel Bilesen")
                .yAxisTitle("Aciklanan Varyans (%)")
                .build();

        chart.getStyler().setLegendPosition(Styler.LegendPosition.InsideNW);
        chart.getStyler().setYAxisMin(0.0);
        chart.getStyler().setYAxisMax(105.0);
        chart.getStyler().setPlotGridLinesVisible(true);
        chart.getStyler().setSeriesColors(new Color[]{new Color(46, 134, 193), new Color(39, 174, 96)});

        chart.addSeries("Bireysel Varyans (%)", pcNames, individualPct);
        chart.addSeries("Kumulatif Varyans (%)", pcNames, cumulativePct);

        BitmapEncoder.saveBitmap(chart, target.toString().replace(".png", ""), BitmapEncoder.BitmapFormat.PNG);
        return target;
    }

    private Path saveLoadingsPlot(PcaResult pcaResult, Path target) throws IOException {
        List<String> features = pcaResult.featureNames();
        double[][] eigenvectors = pcaResult.eigenvectors();

        List<Double> pc1Loadings = new ArrayList<>();
        List<Double> pc2Loadings = new ArrayList<>();

        for (int f = 0; f < features.size(); f++) {
            pc1Loadings.add(eigenvectors[f][0]);
            pc2Loadings.add(eigenvectors[f].length > 1 ? eigenvectors[f][1] : 0.0);
        }

        CategoryChart chart = new CategoryChartBuilder()
                .width(960)
                .height(640)
                .title("Ozellik Yukleri (Feature Loadings) - PC1 ve PC2 Katkilari")
                .xAxisTitle("Iris Ozelligi")
                .yAxisTitle("Ozvektor Katsayisi (Loading)")
                .build();

        chart.getStyler().setLegendPosition(Styler.LegendPosition.InsideNE);
        chart.getStyler().setYAxisMin(-1.0);
        chart.getStyler().setYAxisMax(1.0);
        chart.getStyler().setPlotGridLinesVisible(true);
        chart.getStyler().setSeriesColors(new Color[]{new Color(142, 68, 173), new Color(230, 126, 34)});

        chart.addSeries("PC1 Yukleri", features, pc1Loadings);
        chart.addSeries("PC2 Yukleri", features, pc2Loadings);

        BitmapEncoder.saveBitmap(chart, target.toString().replace(".png", ""), BitmapEncoder.BitmapFormat.PNG);
        return target;
    }
}
