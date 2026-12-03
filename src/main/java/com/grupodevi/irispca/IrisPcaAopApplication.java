package com.grupodevi.irispca;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Iris veri seti PCA analizi ve Spring AOP izleme/performans uygulamasi giris noktasi.
 */
@SpringBootApplication
public class IrisPcaAopApplication {

    public static void main(String[] args) {
        System.setProperty("java.awt.headless", "true");
        SpringApplication.run(IrisPcaAopApplication.class, args);
    }
}
