package com.socialmedia.presentation.dto.response;

public record LoginResponse(String accessToken, String tokenType, long expiresIn, UserInfo user) {
    public record UserInfo(long userId, String username) {}

    @Override
    public String toString() {
        return "LoginResponse[userId=" + user.userId() + "]";
    }
}
