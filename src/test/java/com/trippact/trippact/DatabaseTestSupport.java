package com.trippact.trippact;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

abstract class DatabaseTestSupport {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String postgresUrl = System.getProperty("trippact.test.postgres.url");
        if (postgresUrl != null && !postgresUrl.matches(
                "jdbc:postgresql://(127\\.0\\.0\\.1|localhost):[0-9]{1,5}/trippact_test_[a-z0-9_]+")) {
            throw new IllegalArgumentException("PostgreSQL tests require a disposable loopback database named trippact_test_...");
        }
        // Higher precedence than shell datasource variables: default tests must never use a shared DB.
        registry.add("spring.datasource.url", () -> postgresUrl == null
                ? "jdbc:h2:mem:trippact-test;DB_CLOSE_DELAY=-1" : postgresUrl);
        registry.add("spring.datasource.driver-class-name", () -> postgresUrl == null
                ? "org.h2.Driver" : "org.postgresql.Driver");
        registry.add("spring.datasource.username", () -> postgresUrl == null ? "sa"
                : System.getProperty("trippact.test.postgres.username", "trippact_test"));
        registry.add("spring.datasource.password", () -> postgresUrl == null ? ""
                : System.getProperty("trippact.test.postgres.password", ""));
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }
}
