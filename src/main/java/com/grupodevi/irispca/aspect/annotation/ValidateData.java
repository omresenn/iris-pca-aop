package com.grupodevi.irispca.aspect.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Metoda gonderilen veri seti, matris veya parametrelerin AOP ile dogrulanmasini saglar.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidateData {

    boolean checkPositiveFeatures() default true;
}
