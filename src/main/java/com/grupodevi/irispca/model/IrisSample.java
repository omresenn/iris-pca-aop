package com.grupodevi.irispca.model;

/**
 * Tek bir Iris cicegi gozlemini ve 4 sayisal ozelligini temsil eder.
 */
public record IrisSample(
        int index,
        double sepalLength,
        double sepalWidth,
        double petalLength,
        double petalWidth,
        String species
) {

    public double[] toFeatureArray() {
        return new double[]{sepalLength, sepalWidth, petalLength, petalWidth};
    }
}
