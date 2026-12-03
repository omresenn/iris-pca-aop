package com.grupodevi.irispca.exception;

/**
 * Veri dogrulama kontrollerinde kural ihlali tespit edildiginde firlatilir.
 */
public class DataValidationException extends RuntimeException {

    private final String ruleName;

    public DataValidationException(String ruleName, String message) {
        super(message);
        this.ruleName = ruleName;
    }

    public String getRuleName() {
        return ruleName;
    }
}
