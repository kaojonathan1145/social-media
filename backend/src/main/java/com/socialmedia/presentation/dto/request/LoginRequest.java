package com.socialmedia.presentation.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

public record LoginRequest(
        @NotBlank @Size(max = 20) @Pattern(regexp = "[+]?[0-9]+") String phoneNumber,
        @BcryptPassword @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password) {
    @Override
    public String toString() {
        return "LoginRequest[redacted]";
    }
}
