package com.socialmedia.common.security;

import com.socialmedia.business.service.PostService;
import com.socialmedia.common.config.SecurityConfig;
import com.socialmedia.data.model.Post;
import com.socialmedia.data.repository.PostRepository;
import com.socialmedia.presentation.controller.PostController;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PostController.class)
@Import({SecurityConfig.class, PostService.class, PostRepository.class})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class PostTest {
    private static final String BODY = "{\"content\":\"text\",\"userId\":99}";
    private static final String UPDATE = "EXEC dbo.USP_Post_Update ?, ?, ?, ?";
    private static final String DELETE = "EXEC dbo.USP_Post_Delete ?, ?";
    @Autowired MockMvc mvc;
    @Autowired JwtTokenProvider tokens;
    @MockitoBean JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry registry) {
        String key = JwtTokenProviderTest.randomKey();
        registry.add("JWT_SECRET", () -> key);
    }

    private String bearer() {
        return "Bearer " + tokens.issue(new AuthenticatedUser(7));
    }

    private Post postRow(long id, long owner) {
        return new Post(id, owner, "Author", null, "text", null, Instant.EPOCH, Instant.EPOCH);
    }

    private void lookup(List<Post> rows) {
        when(jdbc.query(eq("EXEC dbo.USP_Post_GetById ?"),
                ArgumentMatchers.<RowMapper<Post>>any(), eq(2L))).thenReturn(rows);
    }

    private UncategorizedSQLException error(int code) {
        return new UncategorizedSQLException("write", null, new SQLException("private SQL", "S0001", code));
    }

    @Test
    void writesUseOnlyJwtSubjectAndIgnoreNoCount() throws Exception {
        when(jdbc.queryForObject("EXEC dbo.USP_Post_Create ?, ?, ?", Long.class, 7L, "text", null))
                .thenReturn(2L);
        mvc.perform(post("/api/posts").header("Authorization", bearer())
                        .contentType("application/json").content(BODY))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.postId").value(2));
        mvc.perform(put("/api/posts/2").header("Authorization", bearer())
                        .contentType("application/json").content(BODY))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.postId").value(2));
        verify(jdbc).update(UPDATE, 2L, 7L, "text", null);
        mvc.perform(delete("/api/posts/2").header("Authorization", bearer()))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        verify(jdbc).update(DELETE, 2L, 7L);
    }

    @Test
    void acceptsTenThousandUtf16UnitsIncludingSupplementaryCharacters() throws Exception {
        String content = "\uD83C\uDF0A".repeat(5_000);
        String body = "{\"content\":\"" + content + "\"}";
        when(jdbc.queryForObject("EXEC dbo.USP_Post_Create ?, ?, ?", Long.class, 7L, content, null))
                .thenReturn(2L);
        mvc.perform(post("/api/posts").header("Authorization", bearer())
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.postId").value(2));
        mvc.perform(put("/api/posts/2").header("Authorization", bearer())
                        .contentType("application/json").content(body))
                .andExpect(status().isOk());
        verify(jdbc).update(UPDATE, 2L, 7L, content, null);
    }

    @Test
    void rejectsTenThousandAndOneUnitsIncludingTrailingSpaceBeforeSql() throws Exception {
        String body = "{\"content\":\"" + "\uD83C\uDF0A".repeat(5_000) + " \"}";
        for (var request : List.of(post("/api/posts"), put("/api/posts/2"))) {
            mvc.perform(request.header("Authorization", bearer()).contentType("application/json").content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }
        verifyNoInteractions(jdbc);
    }

    @Test
    void publicListPreservesOrderAndDetailMapsUtcAndPlainText() throws Exception {
        when(jdbc.query(eq("EXEC dbo.USP_Post_GetAll"), ArgumentMatchers.<RowMapper<Post>>any()))
                .thenReturn(List.of(postRow(2, 7), postRow(5, 8)));
        mvc.perform(get("/api/posts")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].postId").value(2))
                .andExpect(jsonPath("$.data[1].postId").value(5));
        ResultSet rs = mock(ResultSet.class);
        when(rs.getLong("post_id")).thenReturn(2L);
        when(rs.getString("content")).thenReturn("<b>text</b>");
        when(rs.getObject(anyString(), eq(LocalDateTime.class)))
                .thenReturn(LocalDateTime.parse("2026-01-01T00:00:00"));
        when(jdbc.query(eq("EXEC dbo.USP_Post_GetById ?"), ArgumentMatchers.<RowMapper<Post>>any(), eq(2L)))
                .thenAnswer(call -> List.of(call.<RowMapper<Post>>getArgument(1).mapRow(rs, 0)));
        mvc.perform(get("/api/posts/2")).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(jsonPath("$.data.content").value("<b>text</b>"))
                .andExpect(jsonPath("$.data.createdAt").value("2026-01-01T00:00:00Z"));
        mvc.perform(get("/api/posts/3")).andExpect(status().isNotFound());
    }

    @Test
    void anonymousWritesDenied() throws Exception {
        for (var request : List.of(post("/api/posts"), put("/api/posts/2"), delete("/api/posts/2"))) {
            mvc.perform(request).andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(jdbc);
    }

    @Test
    void invalidRequestsDoNotReachSql() throws Exception {
        mvc.perform(get("/api/posts/0")).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/posts/-1").header("Authorization", bearer())).andExpect(status().isBadRequest());
        mvc.perform(post("/api/posts").header("Authorization", bearer())
                .contentType("application/json").content("{\"content\":\"  \"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/posts/2").header("Authorization", bearer()).contentType("application/json")
                .content("{\"content\":\"ok\",\"image\":\"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(jdbc);
    }

    @Test
    void procedureRejectsDifferentOwner() throws Exception {
        lookup(List.of(postRow(2, 99)));
        when(jdbc.update(UPDATE, 2L, 7L, "text", null)).thenThrow(error(50001));
        when(jdbc.update(DELETE, 2L, 7L)).thenThrow(error(50001));
        mvc.perform(put("/api/posts/2").header("Authorization", bearer())
                .contentType("application/json").content(BODY)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/posts/2").header("Authorization", bearer())).andExpect(status().isForbidden());
    }

    @Test
    void concurrentRemovalAndConflictingState() throws Exception {
        when(jdbc.update(DELETE, 2L, 7L)).thenThrow(error(50001));
        lookup(List.of());
        mvc.perform(delete("/api/posts/2").header("Authorization", bearer())).andExpect(status().isNotFound());
        lookup(List.of(postRow(2, 7)));
        mvc.perform(delete("/api/posts/2").header("Authorization", bearer())).andExpect(status().isConflict());
    }

    @Test
    void unrelatedSqlFailureIsSanitized() throws Exception {
        when(jdbc.update(DELETE, 2L, 7L)).thenThrow(error(50002));
        mvc.perform(delete("/api/posts/2").header("Authorization", bearer()))
                .andExpect(status().isInternalServerError()).andExpect(content().string(not(containsString("private SQL"))));
    }
}
