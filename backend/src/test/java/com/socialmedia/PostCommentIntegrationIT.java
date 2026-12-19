package com.socialmedia;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialmedia.data.repository.CommentRepository;
import com.socialmedia.data.repository.PostRepository;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("local")
class PostCommentIntegrationIT extends LocalDatabaseITSupport {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String POSTS = "/api/posts";
    private static final String XSS = "<script>alert('test')</script>";
    private static final String SQL_TEXT = "' OR '1'='1' --";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PostRepository posts;
    @Autowired CommentRepository comments;

    private record Actor(long id, String name, String token) {
        @Override public String toString() { return "Actor[" + id + "]"; }
    }

    private JsonNode call(MockHttpServletRequestBuilder request, Actor actor,
                          Map<String, String> body, int expected) throws Exception {
        if (actor != null) request.header("Authorization", "Bearer " + actor.token());
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body));
        var result = mvc.perform(request).andReturn();
        var response = result.getResponse();
        assertEquals(expected, response.getStatus(), result.getRequest().getMethod()
                + " " + result.getRequest().getRequestURI());
        if (expected == 204) {
            assertEquals(0, response.getContentAsByteArray().length);
            return mapper.nullNode();
        }
        assertTrue(MediaType.APPLICATION_JSON.isCompatibleWith(MediaType.parseMediaType(response.getContentType())));
        return mapper.readTree(response.getContentAsByteArray()).path("data");
    }

    private Actor registerAndLogin() throws Exception {
        String name = "it-" + UUID.randomUUID();
        String phone = "09" + RANDOM.nextLong(100_000_000_000_000L, 1_000_000_000_000_000L);
        String password = UUID.randomUUID().toString();
        long id = call(post("/api/auth/register"), null, Map.of("username", name, "phoneNumber", phone,
                "email", name + "@example.org", "password", password), 201).path("userId").asLong();
        assertTrue(id > 0);
        var login = call(post("/api/auth/login"), null, Map.of("phoneNumber", phone, "password", password), 200);
        assertEquals(id, login.at("/user/userId").asLong());
        String token = login.path("accessToken").asText("");
        assertFalse(token.isBlank());
        return new Actor(id, name, token);
    }

    private JsonNode read(String path) throws Exception {
        return call(get(path), null, null, 200);
    }

    private void missing(String path, Actor owner) throws Exception {
        var body = Map.of("content", "missing");
        call(get(path), null, null, 404);
        call(put(path), owner, body, 404);
        call(delete(path), owner, null, 404);
        call(get(path + "/comments"), null, null, 404);
        call(post(path + "/comments"), owner, body, 404);
    }

    private void verifyComment(JsonNode row, long id, long postId, Actor author, String text) {
        assertEquals(id, row.path("commentId").asLong());
        assertEquals(postId, row.path("postId").asLong());
        assertEquals(author.id(), row.path("userId").asLong());
        assertEquals(author.name(), row.path("username").asText());
        assertEquals(text, row.path("content").asText());
    }

    @Test
    void committedPostAndCommentLifecycle() throws Exception {
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertTrue(pool.isAutoCommit());
        Actor owner = registerAndLogin();
        Actor other = registerAndLogin();
        assertNotEquals(owner.id(), other.id());

        var initial = Map.of("content", XSS);
        call(post(POSTS), null, initial, 401);
        call(post(POSTS), owner, Map.of("content", " "), 400);
        call(get(POSTS + "/0"), null, null, 400);
        call(get(POSTS + "/-1/comments"), null, null, 400);
        assertTrue(posts.findById(Long.MAX_VALUE).isEmpty());
        missing(POSTS + "/" + Long.MAX_VALUE, owner);

        long id = call(post(POSTS), owner, initial, 201).path("postId").asLong();
        assertTrue(id > 0);
        String path = POSTS + "/" + id;
        String thread = path + "/comments";
        var created = read(path);
        assertEquals(id, created.path("postId").asLong());
        assertEquals(owner.id(), created.path("userId").asLong());
        assertEquals(XSS, created.path("content").asText());
        assertEquals(XSS, posts.findById(id).orElseThrow().content());
        assertTrue(read(POSTS).valueStream().anyMatch(created::equals));
        var empty = read(thread);
        assertTrue(empty.isArray() && empty.isEmpty());

        call(put(path), null, initial, 401);
        call(delete(path), null, null, 401);
        call(post(thread), null, initial, 401);
        call(put(path), owner, Map.of("content", " "), 400);
        call(post(thread), owner, Map.of("content", " "), 400);
        call(post(thread), owner, Map.of("content", "x".repeat(1001)), 400);
        call(put(path), owner, Map.of("content", SQL_TEXT), 200);
        assertEquals(SQL_TEXT, posts.findById(id).orElseThrow().content());
        var updated = read(path);
        assertEquals(SQL_TEXT, updated.path("content").asText());

        long first = call(post(thread), owner, initial, 201).path("commentId").asLong();
        long second = call(post(thread), other, Map.of("content", SQL_TEXT), 201).path("commentId").asLong();
        assertTrue(first > 0 && second > 0 && first != second);
        var rows = read(thread);
        assertEquals(2, rows.size());
        verifyComment(rows.get(0), first, id, owner, XSS);
        verifyComment(rows.get(1), second, id, other, SQL_TEXT);

        call(put(path), other, initial, 403);
        assertEquals(updated, read(path));
        call(delete(path), other, null, 403);
        assertEquals(updated, read(path));
        assertEquals(rows, read(thread));

        // Separate autocommit SP calls check both tables independently of the HTTP parent check.
        assertEquals(2, comments.findByPostId(id).size());
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        call(delete(path), owner, null, 204);
        assertTrue(posts.findById(id).isEmpty());
        assertTrue(comments.findByPostId(id).isEmpty());
        missing(path, owner);
    }

    @Test
    void deleteFailureRollsBackPostAndComments() throws Exception {
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertTrue(pool.isAutoCommit());
        Actor owner = registerAndLogin();
        String marker = "IT-ROLLBACK:" + UUID.randomUUID();
        long id = call(post(POSTS), owner, Map.of("content", marker), 201).path("postId").asLong();
        assertTrue(id > 0);
        String path = POSTS + "/" + id;
        for (int i = 0; i < 2; i++) {
            call(post(path + "/comments"), owner, Map.of("content", "rollback-" + i), 201);
        }
        var original = posts.findById(id).orElseThrow();
        assertEquals(marker, original.content());
        var replies = comments.findByPostId(id);
        assertEquals(2, replies.size());

        var result = mvc.perform(delete(path).header("Authorization", "Bearer " + owner.token())).andReturn();
        assertEquals(500, result.getResponse().getStatus(), "Enable DB/test/03_EnableDeleteFailure.sql first");
        assertTrue(isInjectedFailure(result.getResolvedException()), "Expected trigger error 51042");
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        assertEquals(original, posts.findById(id).orElseThrow());
        assertEquals(replies, comments.findByPostId(id));
    }

    private boolean isInjectedFailure(Exception exception) {
        if (!(exception instanceof DataAccessException failure)) return false;
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                for (Throwable detail : sql) {
                    if (detail instanceof SQLException error && error.getErrorCode() == 51042) return true;
                }
            }
        }
        return false;
    }
}
