package com.socialmedia.presentation.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostRequest(
        @NotBlank @Size(max = 10_000) String content,
        @Size(max = 500) String image) {}
