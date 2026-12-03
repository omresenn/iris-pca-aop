package com.grupodevi.irispca.exception;

/**
 * PCA matris ayristirma veya boyut indirgeme hesaplamalarinda hata olustugunda firlatilir.
 */
public class PcaComputationException extends RuntimeException {

    public PcaComputationException(String message) {
        super(message);
    }

    public PcaComputationException(String message, Throwable cause) {
        super(message, cause);
    }
}
