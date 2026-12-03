package com.grupodevi.irispca.aspect;

import com.grupodevi.irispca.aspect.annotation.HandlePipelineError;
import com.grupodevi.irispca.exception.DataValidationException;
import com.grupodevi.irispca.exception.DatasetLoadException;
import com.grupodevi.irispca.exception.PcaComputationException;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Pipeline metodlarinda olusan hatalari siniflandirarak merkezi olarak yakalar ve raporlar.
 */
@Aspect
@Order(3)
@Component
public class ExceptionHandlingAspect {

    private static final Logger log = LoggerFactory.getLogger(ExceptionHandlingAspect.class);

    @AfterThrowing(
            pointcut = "@annotation(com.grupodevi.irispca.aspect.annotation.HandlePipelineError) || within(com.grupodevi.irispca.service..*)",
            throwing = "ex"
    )
    public void handleException(JoinPoint joinPoint, Throwable ex) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        HandlePipelineError handlePipelineError = signature.getMethod().getAnnotation(HandlePipelineError.class);
        String stage = resolveStage(joinPoint, handlePipelineError);
        String errorCategory = classifyException(ex);

        log.error("[AOP-HATA] Asama: {} | Kategori: {} | Mesaj: {}",
                stage, errorCategory, ex.getMessage());

        if (ex instanceof DataValidationException validationEx) {
            log.warn("[AOP-HATA-DETAY] Ihlal edilen dogrulama kurali: {}", validationEx.getRuleName());
        } else if (ex.getCause() != null) {
            log.error("[AOP-HATA-DETAY] Kok neden: {} - {}",
                    ex.getCause().getClass().getSimpleName(), ex.getCause().getMessage());
        }
    }

    private String resolveStage(JoinPoint joinPoint, HandlePipelineError annotation) {
        if (annotation != null && !annotation.stage().isBlank()) {
            return annotation.stage();
        }
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        return signature.getDeclaringType().getSimpleName() + "." + signature.getName();
    }

    private String classifyException(Throwable ex) {
        if (ex instanceof DataValidationException) {
            return "VERI_DOGRULAMA_HATASI";
        }
        if (ex instanceof DatasetLoadException) {
            return "VERI_YUKLEME_HATASI";
        }
        if (ex instanceof PcaComputationException) {
            return "PCA_HESAPLAMA_HATASI";
        }
        return "BEKLENMEYEN_SISTEM_HATASI";
    }
}
