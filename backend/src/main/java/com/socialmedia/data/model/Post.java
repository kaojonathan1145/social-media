package com.socialmedia.data.model;

import java.time.Instant;

public record Post(long postId, long userId, String username, String coverImage,
                   String content, String image, Instant createdAt, Instant updatedAt) {}
