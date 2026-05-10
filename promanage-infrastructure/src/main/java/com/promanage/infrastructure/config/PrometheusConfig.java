package com.promanage.infrastructure.config;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.prometheus.PrometheusConfig;
import io.micrometer.prometheus.PrometheusMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.actuate.autoconfigure.metrics.MetricsProperties;
import org.springframework.boot.actuate.metrics.export.ConditionalOnExportToPrometheus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Prometheus 配置类
 * 用于配置 Prometheus 指标收集和导出
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MetricsProperties.class)
@ConditionalOnClass(PrometheusMeterRegistry.class)
@ConditionalOnProperty(prefix = "management.prometheus.metrics.export", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PrometheusConfig {

    @Bean
    @ConditionalOnMissingBean
    PrometheusMeterRegistryCustomizer prometheusMeterRegistryCustomizer(MetricsProperties properties) {
        return new PrometheusMeterRegistryCustomizer(properties);
    }

    static class PrometheusMeterRegistryCustomizer {

        private final MetricsProperties properties;

        PrometheusMeterRegistryCustomizer(MetricsProperties properties) {
            this.properties = properties;
        }

        public void customize(PrometheusMeterRegistry registry) {
            log.info("Customizing Prometheus Meter Registry");
        }
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnExportToPrometheus
    PrometheusConfig prometheusConfig() {
        return new PrometheusConfig() {
            @Override
            public String get(String key) {
                return null;
            }
        };
    }
}
