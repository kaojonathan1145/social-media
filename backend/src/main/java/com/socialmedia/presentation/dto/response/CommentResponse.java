package com.socialmedia.presentation.dto.response;

import com.socialmedia.data.model.Comment;
import java.time.Instant;

/** Render content as plain text, never as HTML. */
public record CommentResponse(long commentId, long userId, long postId, String username,
                              String coverImage, String content, Instant createdAt) {
    public static CommentResponse from(Comment comment) {
        return new CommentResponse(comment.commentId(), comment.userId(), comment.postId(),
                comment.username(), comment.coverImage(), comment.content(), comment.createdAt());
    }
}
