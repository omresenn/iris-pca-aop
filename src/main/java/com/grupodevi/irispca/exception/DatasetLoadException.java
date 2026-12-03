package com.grupodevi.irispca.exception;

/**
 * Veri seti okuma veya CSV ayristirma sirasinda hata olustugunda firlatilir.
 */
public class DatasetLoadException extends RuntimeException {

    public DatasetLoadException(String message) {
        super(message);
    }

    public DatasetLoadException(String message, Throwable cause) {
        super(message, cause);
    }
}
