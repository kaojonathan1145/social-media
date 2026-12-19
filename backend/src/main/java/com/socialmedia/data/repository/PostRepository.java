package com.socialmedia.data.repository;

import com.socialmedia.data.model.Post;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class PostRepository {
    private static final RowMapper<Post> MAPPER = (rs, row) -> new Post(
            rs.getLong("post_id"), rs.getLong("user_id"), rs.getString("username"),
            rs.getString("cover_image"), rs.getString("content"), rs.getString("image"),
            rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
            rs.getObject("updated_at", LocalDateTime.class).toInstant(ZoneOffset.UTC));

    private final JdbcTemplate jdbc;

    public PostRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long create(long userId, String content, String image) {
        return jdbc.queryForObject("EXEC dbo.USP_Post_Create ?, ?, ?", Long.class, userId, content, image);
    }

    public List<Post> findAll() {
        return jdbc.query("EXEC dbo.USP_Post_GetAll", MAPPER);
    }

    public Optional<Post> findById(long postId) {
        return DataAccessUtils.optionalResult(jdbc.query("EXEC dbo.USP_Post_GetById ?", MAPPER, postId));
    }

    public boolean update(long postId, long userId, String content, String image) {
        return executeOwned("EXEC dbo.USP_Post_Update ?, ?, ?, ?", postId, userId, content, image);
    }

    public boolean delete(long postId, long userId) {
        return executeOwned("EXEC dbo.USP_Post_Delete ?, ?", postId, userId);
    }

    // Both procedures use SET NOCOUNT ON. Only THROW 50001 signals an ownership/missing-row miss.
    private boolean executeOwned(String sql, Object... parameters) {
        try {
            jdbc.update(sql, parameters);
            return true;
        } catch (DataAccessException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sqlError && sqlError.getErrorCode() == 50001) {
                return false;
            }
            throw ex;
        }
    }
}
