package com.socialmedia.presentation.dto.response;

import com.socialmedia.data.model.Post;
import java.time.Instant;

/** Content is untrusted plain text. Render with textContent or escaped interpolation, never innerHTML. */
public record PostResponse(long postId, long userId, String username, String coverImage,
                           String content, String image, Instant createdAt, Instant updatedAt) {
    public static PostResponse from(Post post) {
        return new PostResponse(post.postId(), post.userId(), post.username(), post.coverImage(),
                post.content(), post.image(), post.createdAt(), post.updatedAt());
    }
}
