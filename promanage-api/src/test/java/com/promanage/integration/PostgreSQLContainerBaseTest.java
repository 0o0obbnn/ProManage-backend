package com.promanage.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Supabase PostgreSQL integration test base class.
 * <p>
 * Connects to the real Supabase PostgreSQL database via application-integration.yml.
 * Tests are wrapped in @Transactional for automatic rollback after each test.
 * </p>
 *
 * @author ProManage Team
 */
@SpringBootTest
@Transactional
@ActiveProfiles("integration")
public abstract class PostgreSQLContainerBaseTest {
}
