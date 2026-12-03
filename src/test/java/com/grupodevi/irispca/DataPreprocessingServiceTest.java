package com.grupodevi.irispca;

import com.grupodevi.irispca.model.DatasetProfile;
import com.grupodevi.irispca.model.IrisDataset;
import com.grupodevi.irispca.model.IrisSample;
import com.grupodevi.irispca.service.DataLoaderService;
import com.grupodevi.irispca.service.DataPreprocessingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class DataPreprocessingServiceTest {

    @Autowired
    private DataLoaderService dataLoaderService;

    @Autowired
    private DataPreprocessingService preprocessingService;

    @Test
    void shouldProfileIrisDatasetAccurately() {
        IrisDataset dataset = dataLoaderService.loadDataset("data/iris.csv");
        DatasetProfile profile = preprocessingService.inspectDataset(dataset);

        assertEquals(150, profile.totalSamples());
        assertEquals(4, profile.featureCount());
        assertEquals(50L, profile.speciesDistribution().get("Iris-setosa"));
        assertEquals(50L, profile.speciesDistribution().get("Iris-versicolor"));
        assertEquals(50L, profile.speciesDistribution().get("Iris-virginica"));

        // Korelasyon matrisi kosegeni 1.0 olmali ve simetrik olmali
        double[][] corr = profile.correlationMatrix();
        for (int i = 0; i < 4; i++) {
            assertEquals(1.0, corr[i][i], 1e-9);
            for (int j = 0; j < 4; j++) {
                assertEquals(corr[i][j], corr[j][i], 1e-9);
            }
        }
        // Petal length ile petal width arasinda guclu pozitif korelasyon (> 0.95)
        assertTrue(corr[2][3] > 0.95);
    }

    @Test
    void shouldImputeMissingValuesDuringCleaning() {
        List<IrisSample> dirtySamples = List.of(
                new IrisSample(1, 5.0, 3.4, 1.5, 0.2, "Iris-setosa"),
                new IrisSample(2, Double.NaN, 3.0, 1.4, 0.2, "Iris-setosa"),
                new IrisSample(3, 5.2, 3.6, 1.6, 0.4, "Iris-setosa")
        );

        IrisDataset cleaned = preprocessingService.cleanMissingValues(dirtySamples);
        assertEquals(3, cleaned.getSampleCount());
        assertEquals(5.1, cleaned.getSamples().get(1).sepalLength(), 1e-6);
    }
}
