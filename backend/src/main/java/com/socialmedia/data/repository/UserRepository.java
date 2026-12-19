package com.socialmedia.data.repository;

import com.socialmedia.data.model.User;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long register(String username, String phoneNumber, String email, String passwordHash) {
        try {
            return jdbc.queryForObject("EXEC dbo.USP_User_Register ?, ?, ?, ?", Long.class,
                    username, phoneNumber, email, passwordHash);
        } catch (DataAccessException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sql
                    && (sql.getErrorCode() == 2601 || sql.getErrorCode() == 2627)) {
                throw new DuplicateKeyException("Duplicate user", ex);
            }
            throw ex;
        }
    }

    public Optional<User> findByPhone(String phoneNumber) {
        return DataAccessUtils.optionalResult(jdbc.query("EXEC dbo.USP_User_GetByPhone ?",
                (rs, row) -> new User(rs.getLong("user_id"), rs.getString("username"),
                        rs.getString("phone_number"), rs.getString("password_hash")), phoneNumber));
    }

    public Optional<User.Profile> findById(long userId) {
        return DataAccessUtils.optionalResult(jdbc.query("EXEC dbo.USP_User_GetById ?",
                (rs, row) -> new User.Profile(rs.getLong("user_id"), rs.getString("username"),
                        rs.getString("cover_image"), rs.getString("biography"),
                        rs.getObject("created_at", LocalDateTime.class)), userId));
    }
}
