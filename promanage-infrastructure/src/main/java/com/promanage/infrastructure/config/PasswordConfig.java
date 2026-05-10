package com.promanage.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password Encoding Configuration
 * <p>
 * Separated from SecurityConfig to avoid circular dependencies.
 * </p>
 */
@Configuration
public class PasswordConfig {

    /**
     * Configure PasswordEncoder bean
     * <p>
     * Uses BCrypt for secure password hashing
     * </p>
     *
     * @return PasswordEncoder BCrypt password encoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
