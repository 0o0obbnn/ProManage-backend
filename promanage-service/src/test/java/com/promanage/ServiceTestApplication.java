package com.promanage;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

/**
 * Test bootstrap configuration for service-module integration tests.
 *
 * <p>Spring Boot test discovery searches upward from test packages for a
 * {@code @SpringBootConfiguration}. The service module has no production
 * boot application class, so we provide one in test scope.</p>
 */
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(basePackages = "com.promanage")
public class ServiceTestApplication {
}
