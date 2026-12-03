package com.grupodevi.irispca.aspect.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Metodun firlattigi hatalarin merkezi AOP hata yonetimi katmani tarafindan yakalanip raporlanmasini saglar.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface HandlePipelineError {

    String stage() default "";
}
