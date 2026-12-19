package com.socialmedia.common.security;

import java.security.Principal;

public record AuthenticatedUser(long userId) implements Principal {
    public AuthenticatedUser {
        if (userId <= 0) throw new IllegalArgumentException("Invalid user ID");
    }

    @Override
    public String getName() {
        return Long.toString(userId);
    }
}
