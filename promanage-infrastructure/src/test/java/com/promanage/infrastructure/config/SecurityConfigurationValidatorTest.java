package com.promanage.infrastructure.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigurationValidatorTest {

    @Test
    void whenJwtSecretIsMissing_thenThrowException() {
        SecurityConfigurationValidator validator = new SecurityConfigurationValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "");
        
        ApplicationArguments args = new DefaultApplicationArguments();
        assertThrows(IllegalStateException.class, () -> validator.run(args));
    }

    @Test
    void whenJwtSecretIsTooShort_thenThrowException() {
        SecurityConfigurationValidator validator = new SecurityConfigurationValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "short-secret");
        
        ApplicationArguments args = new DefaultApplicationArguments();
        assertThrows(IllegalStateException.class, () -> validator.run(args));
    }

    @Test
    void whenJwtSecretIsDefaultValue_thenThrowException() {
        SecurityConfigurationValidator validator = new SecurityConfigurationValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "your-secret-key-that-is-very-long-and-seems-safe");
        
        ApplicationArguments args = new DefaultApplicationArguments();
        assertThrows(IllegalStateException.class, () -> validator.run(args));
    }

    @Test
    void whenJwtSecretIsValid_thenSuccess() {
        SecurityConfigurationValidator validator = new SecurityConfigurationValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "a-very-strong-and-unique-secret-key-that-is-at-least-32-chars-long");
        ReflectionTestUtils.setField(validator, "activeProfile", "dev");
        
        ApplicationArguments args = new DefaultApplicationArguments();
        assertDoesNotThrow(() -> validator.run(args));
    }

    @Test
    void whenProductionAndDefaultPassword_thenLogWarning() {
        SecurityConfigurationValidator validator = new SecurityConfigurationValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "a-very-strong-and-unique-secret-key-that-is-at-least-32-chars-long");
        ReflectionTestUtils.setField(validator, "dbPassword", "postgres");
        ReflectionTestUtils.setField(validator, "activeProfile", "prod");

        ApplicationArguments args = new DefaultApplicationArguments();
        // Currently only logs a warning, doesn't throw
        assertDoesNotThrow(() -> validator.run(args));
    }

    @Test
    void whenJwtSecretContainsDevDefaultPlaceholder_thenThrowException() {
        SecurityConfigurationValidator validator = new SecurityConfigurationValidator();
        ReflectionTestUtils.setField(validator, "jwtSecret", "promanage-backend-dev-jwt-secret-key-2026-do-not-use-in-production-!!");
        ReflectionTestUtils.setField(validator, "activeProfile", "dev");

        ApplicationArguments args = new DefaultApplicationArguments();
        assertThrows(IllegalStateException.class, () -> validator.run(args),
            "Should reject the known default JWT secret placeholder value");
    }
}
