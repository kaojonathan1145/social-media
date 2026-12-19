package com.socialmedia;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("local")
class DatabaseConnectionIT extends LocalDatabaseITSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void canExecuteGetAllPostsEvenWhenEmpty() {
        try {
            jdbcTemplate.query("EXEC dbo.USP_Post_GetAll", results -> {
                assertTrue(results.getMetaData().getColumnCount() > 0,
                        "Expected a result set with columns");
                return null;
            });
        } catch (DataAccessException exception) {
            // SQL Server login errors can include the username.
            if (exception.getMostSpecificCause() instanceof SQLException sql) {
                fail("Database call failed (SQL Server error code " + sql.getErrorCode() + ")");
            }
            fail("Database call failed (" + exception.getClass().getSimpleName() + ")");
        }
    }
}
