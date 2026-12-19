package com.socialmedia.common.security;

import com.socialmedia.business.service.CommentService;
import com.socialmedia.common.config.SecurityConfig;
import com.socialmedia.data.model.Comment;
import com.socialmedia.data.model.Post;
import com.socialmedia.data.repository.CommentRepository;
import com.socialmedia.data.repository.PostRepository;
import com.socialmedia.presentation.controller.CommentController;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CommentController.class)
@Import({SecurityConfig.class, CommentService.class, CommentRepository.class})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class CommentTest {
    private static final String PATH = "/api/posts/2/comments";
    private static final String CREATE = "EXEC dbo.USP_Comment_Create ?, ?, ?";
    private static final Post POST = new Post(2, 99, "Owner", null, "text", null, Instant.EPOCH, Instant.EPOCH);
    @Autowired MockMvc mvc;
    @Autowired JwtTokenProvider tokens;
    @MockitoBean JdbcTemplate jdbc;
    @MockitoBean PostRepository posts;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        String key = JwtTokenProviderTest.randomKey();
        registry.add("JWT_SECRET", () -> key);
    }

    private ResultActions submit(long id, String content) throws Exception {
        return mvc.perform(post("/api/posts/{id}/comments", id)
                .header("Authorization", "Bearer " + tokens.issue(new AuthenticatedUser(7)))
                .contentType("application/json")
                .content("{\"userId\":99,\"content\":\"" + content + "\"}"));
    }

    @Test
    void usesJwtIdentityAtContentLimit() throws Exception {
        String content = "文".repeat(1000);
        when(posts.findById(2)).thenReturn(Optional.of(POST));
        when(jdbc.queryForObject(CREATE, Long.class, 7L, 2L, content)).thenReturn(31L);
        submit(2, content).andExpect(status().isCreated()).andExpect(jsonPath("$.data.commentId").value(31));
    }

    @Test
    void publicListKeepsDatabaseOrderUtcAndPlainText() throws Exception {
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong("comment_id")).thenReturn(8L, 3L);
        when(rs.getString("content")).thenReturn("<b>text</b>");
        when(rs.getObject("created_at", LocalDateTime.class))
                .thenReturn(LocalDateTime.parse("2026-12-01T01:02:03"));
        when(jdbc.query(eq("EXEC dbo.USP_Comment_GetByPostId ?"),
                ArgumentMatchers.<RowMapper<Comment>>any(), eq(2L))).thenAnswer(call -> {
                    RowMapper<Comment> mapper = call.getArgument(1);
                    return List.of(mapper.mapRow(rs, 0), mapper.mapRow(rs, 1));
                });
        mvc.perform(get(PATH)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].commentId").value(8))
                .andExpect(jsonPath("$.data[1].commentId").value(3))
                .andExpect(jsonPath("$.data[0].content").value("<b>text</b>"))
                .andExpect(jsonPath("$.data[0].createdAt").value("2026-12-01T01:02:03Z"));
    }

    @Test
    void existingPostCanHaveNoComments() throws Exception {
        when(posts.findById(2)).thenReturn(Optional.of(POST));
        mvc.perform(get(PATH)).andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void anonymousCreationDenied() throws Exception {
        mvc.perform(post(PATH)).andExpect(status().isUnauthorized());
        verifyNoInteractions(jdbc, posts);
    }

    @Test
    void invalidInputRejectedBeforeSql() throws Exception {
        mvc.perform(get("/api/posts/0/comments")).andExpect(status().isBadRequest());
        submit(-1, "text").andExpect(status().isBadRequest());
        submit(2, "   ").andExpect(status().isBadRequest());
        submit(2, "x".repeat(1001)).andExpect(status().isBadRequest());
        verifyNoInteractions(jdbc, posts);
    }

    @Test
    void missingPost() throws Exception {
        submit(2, "text").andExpect(status().isNotFound());
        verifyNoInteractions(jdbc);
        mvc.perform(get(PATH)).andExpect(status().isNotFound());
    }

    private void rejectInsert() {
        when(jdbc.queryForObject(CREATE, Long.class, 7L, 2L, "text"))
                .thenThrow(new DataIntegrityViolationException("private SQL",
                        new SQLException("private SQL", "23000", 547)));
    }

    @Test
    void concurrentPostDeletion() throws Exception {
        when(posts.findById(2)).thenReturn(Optional.of(POST)).thenReturn(Optional.empty());
        rejectInsert();
        submit(2, "text").andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("private SQL"))));
        verify(posts, times(2)).findById(2);
    }

    @Test
    void otherForeignKeyConflict() throws Exception {
        when(posts.findById(2)).thenReturn(Optional.of(POST));
        rejectInsert();
        submit(2, "text").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CONFLICT"));
    }
}
