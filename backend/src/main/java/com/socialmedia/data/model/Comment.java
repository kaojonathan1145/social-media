package com.socialmedia.data.model;

import java.time.Instant;

public record Comment(long commentId, long userId, long postId, String username,
                      String coverImage, String content, Instant createdAt) {}
