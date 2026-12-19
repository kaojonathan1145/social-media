package com.socialmedia.presentation.controller;

import com.socialmedia.business.service.PostService;
import com.socialmedia.common.security.AuthenticatedUser;
import com.socialmedia.presentation.dto.request.PostRequest;
import com.socialmedia.presentation.dto.response.ApiResponse;
import com.socialmedia.presentation.dto.response.PostIdResponse;
import com.socialmedia.presentation.dto.response.PostResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/posts", produces = MediaType.APPLICATION_JSON_VALUE)
public class PostController {
    private final PostService posts;

    public PostController(PostService posts) {
        this.posts = posts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<PostIdResponse> create(@AuthenticationPrincipal AuthenticatedUser author,
                                               @Valid @RequestBody PostRequest request) {
        return ApiResponse.success(posts.create(author, request));
    }

    @GetMapping
    public ApiResponse<List<PostResponse>> findAll() {
        return ApiResponse.success(posts.findAll());
    }

    @GetMapping("/{id}")
    public ApiResponse<PostResponse> findById(@PathVariable @Positive long id) {
        return ApiResponse.success(posts.findById(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<PostIdResponse> update(@PathVariable @Positive long id,
                                              @AuthenticationPrincipal AuthenticatedUser author,
                                              @Valid @RequestBody PostRequest request) {
        return ApiResponse.success(posts.update(id, author, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive long id, @AuthenticationPrincipal AuthenticatedUser author) {
        posts.delete(id, author);
    }
}
