package com.socialmedia.data.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record User(long userId, String username, String phoneNumber, @JsonIgnore String passwordHash) {
    @Override
    public String toString() {
        return "User[id=" + userId + "]";
    }

    public record Profile(long userId, String username, String coverImage, String biography,
                          java.time.LocalDateTime createdAt) {}
}
