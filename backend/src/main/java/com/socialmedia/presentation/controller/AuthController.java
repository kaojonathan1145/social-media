package com.socialmedia.presentation.controller;

import com.socialmedia.business.service.AuthService;
import com.socialmedia.presentation.dto.request.LoginRequest;
import com.socialmedia.presentation.dto.request.RegisterRequest;
import com.socialmedia.presentation.dto.response.ApiResponse;
import com.socialmedia.presentation.dto.response.LoginResponse;
import com.socialmedia.presentation.dto.response.RegisterResponse;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(auth.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(auth.login(request));
    }
}
