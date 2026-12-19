package com.socialmedia;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.assertTrue;

abstract class LocalDatabaseITSupport {
    private static final String DATABASE = "SocialMedia_Test";
    private static final String URL = "jdbc:sqlserver://127.0.0.1:1433;databaseName=" + DATABASE
            + ";encrypt=true;trustServerCertificate=true";

    @Autowired HikariDataSource pool;

    @BeforeAll
    static void requireExplicitOptIn() {
        assertTrue(DATABASE.equals(System.getenv("DB_NAME")), "Live tests require DB_NAME=SocialMedia_Test");
    }

    @BeforeEach
    void verifyTarget() throws SQLException {
        assertTrue(URL.equals(pool.getJdbcUrl()), "Unexpected live test JDBC target");
        assertTrue("social_media_app".equals(pool.getUsername()), "Use the application login only");
        try (var connection = pool.getConnection()) {
            assertTrue(DATABASE.equals(connection.getCatalog()), "Unexpected SQL Server catalog");
        }
    }
}
