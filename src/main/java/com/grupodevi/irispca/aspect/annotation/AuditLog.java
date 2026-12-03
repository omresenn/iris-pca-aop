package com.grupodevi.irispca.aspect.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Islem adimlarinin giris, cikis ve sonuc ozetlerinin AOP ile loglanmasini saglar.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuditLog {

    String stepName() default "";
}
