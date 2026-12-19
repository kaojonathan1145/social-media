package com.socialmedia.presentation.controller;

import com.socialmedia.business.service.CommentService;
import com.socialmedia.common.security.AuthenticatedUser;
import com.socialmedia.presentation.dto.request.CommentRequest;
import com.socialmedia.presentation.dto.response.ApiResponse;
import com.socialmedia.presentation.dto.response.CommentIdResponse;
import com.socialmedia.presentation.dto.response.CommentResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = "/api/posts/{postId}/comments", produces = MediaType.APPLICATION_JSON_VALUE)
public class CommentController {
    private final CommentService comments;

    public CommentController(CommentService comments) {
        this.comments = comments;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CommentIdResponse> create(@PathVariable @Positive long postId,
                                                @AuthenticationPrincipal AuthenticatedUser author,
                                                @Valid @RequestBody CommentRequest request) {
        return ApiResponse.success(comments.create(postId, author, request));
    }

    @GetMapping
    public ApiResponse<List<CommentResponse>> findByPostId(@PathVariable @Positive long postId) {
        return ApiResponse.success(comments.findByPostId(postId));
    }
}
