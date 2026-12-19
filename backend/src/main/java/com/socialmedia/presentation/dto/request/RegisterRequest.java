package com.socialmedia.presentation.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

public record RegisterRequest(
        @NotBlank @Size(max = 50) String username,
        @NotBlank @Size(max = 20) @Pattern(regexp = "[+]?[0-9]+") String phoneNumber,
        @NotBlank @Email @Size(max = 254) String email,
        @BcryptPassword @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password) {
    @Override
    public String toString() {
        return "RegisterRequest[redacted]";
    }
}
