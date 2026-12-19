package com.socialmedia.presentation.dto.response;

import com.socialmedia.common.exception.ErrorCode;

public record ApiResponse<T>(String code, String message, T data) {
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>("OK", "OK", data);
    }

    public static ApiResponse<Void> error(ErrorCode code) {
        return new ApiResponse<>(code.name(), code.status().getReasonPhrase(), null);
    }
}
