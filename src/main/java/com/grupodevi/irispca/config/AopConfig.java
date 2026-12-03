package com.grupodevi.irispca.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * Spring AOP proxy mekanizmasini (CGLIB sinif tabanli proxy dahil) etkinlestirir.
 */
@Configuration
@EnableAspectJAutoProxy(proxyTargetClass = true)
public class AopConfig {
}
