package com.socialmedia.data.repository;

import com.socialmedia.data.model.Comment;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.OptionalLong;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CommentRepository {
    private final JdbcTemplate jdbc;

    public CommentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Empty indicates SQL Server rejected a reference to the post or author. */
    public OptionalLong create(long userId, long postId, String content) {
        try {
            return OptionalLong.of(jdbc.queryForObject("EXEC dbo.USP_Comment_Create ?, ?, ?",
                    Long.class, userId, postId, content));
        } catch (DataAccessException ex) {
            if (ex.getMostSpecificCause() instanceof SQLException sql && sql.getErrorCode() == 547) {
                return OptionalLong.empty();
            }
            throw ex;
        }
    }

    public List<Comment> findByPostId(long postId) {
        return jdbc.query("EXEC dbo.USP_Comment_GetByPostId ?", (rs, row) -> new Comment(
                rs.getLong("comment_id"), rs.getLong("user_id"), rs.getLong("post_id"),
                rs.getString("username"), rs.getString("cover_image"), rs.getString("content"),
                rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC)), postId);
    }
}
