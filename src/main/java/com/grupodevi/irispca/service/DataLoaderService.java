package com.grupodevi.irispca.service;

import com.grupodevi.irispca.aspect.annotation.AuditLog;
import com.grupodevi.irispca.aspect.annotation.HandlePipelineError;
import com.grupodevi.irispca.aspect.annotation.MeasurePerformance;
import com.grupodevi.irispca.aspect.annotation.ValidateData;
import com.grupodevi.irispca.exception.DatasetLoadException;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.IrisSample;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Iris veri setini CSV kaynagindan okuyup domain modeline donusturur.
 */
@Service
public class DataLoaderService {

    @AuditLog(stepName = "Veri Seti Yukleme")
    @MeasurePerformance(operation = "CSV Veri Yukleme")
    @ValidateData
    @HandlePipelineError(stage = "Veri Yukleme")
    public IrisDataset loadDataset(String path) {
        List<IrisSample> samples = new ArrayList<>();
        List<String> featureNames = IrisDataset.DEFAULT_FEATURE_NAMES;
        int skippedRows = 0;

        try (InputStream stream = openStream(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.isBlank()) {
                throw new DatasetLoadException("CSV dosyasi bos veya baslik satiri eksik: " + path);
            }

            String[] headers = headerLine.split(",");
            if (headers.length >= 5) {
                featureNames = Arrays.stream(headers, 0, 4)
                        .map(String::trim)
                        .toList();
            }

            String line;
            int rowIndex = 0;
            while ((line = reader.readLine()) != null) {
                rowIndex++;
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split(",");
                if (parts.length < 5) {
                    skippedRows++;
                    continue;
                }
                try {
                    double sepalLength = Double.parseDouble(parts[0].trim());
                    double sepalWidth = Double.parseDouble(parts[1].trim());
                    double petalLength = Double.parseDouble(parts[2].trim());
                    double petalWidth = Double.parseDouble(parts[3].trim());
                    String species = parts[4].trim();

                    samples.add(new IrisSample(
                            rowIndex,
                            sepalLength,
                            sepalWidth,
                            petalLength,
                            petalWidth,
                            species
                    ));
                } catch (NumberFormatException ex) {
                    skippedRows++;
                }
            }
        } catch (IOException ex) {
            throw new DatasetLoadException("Veri seti okunurken G/C hatasi olustu: " + path, ex);
        }

        if (samples.isEmpty()) {
            throw new DatasetLoadException("Veri setinden gecerli hicbir gozlem okunamadi: " + path);
        }

        return new IrisDataset(samples, featureNames, skippedRows);
    }

    private InputStream openStream(String path) throws IOException {
        Path fsPath = Path.of(path);
        if (Files.exists(fsPath) && Files.isRegularFile(fsPath)) {
            return Files.newInputStream(fsPath);
        }
        ClassPathResource resource = new ClassPathResource(path);
        if (!resource.exists()) {
            throw new DatasetLoadException("Veri seti dosyasi bulunamadi: " + path);
        }
        return resource.getInputStream();
    }
}
