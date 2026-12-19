package com.socialmedia.business.service;

import com.socialmedia.common.exception.BusinessException;
import com.socialmedia.common.exception.ErrorCode;
import com.socialmedia.common.security.AuthenticatedUser;
import com.socialmedia.common.security.JwtTokenProvider;
import com.socialmedia.data.model.User;
import com.socialmedia.data.repository.UserRepository;
import com.socialmedia.presentation.dto.request.LoginRequest;
import com.socialmedia.presentation.dto.request.RegisterRequest;
import com.socialmedia.presentation.dto.response.LoginResponse;
import com.socialmedia.presentation.dto.response.RegisterResponse;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtTokenProvider tokens;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtTokenProvider tokens) {
        this.users = users;
        this.encoder = encoder;
        this.tokens = tokens;
        // Keep the BCrypt cost on the unknown-phone path.
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    public RegisterResponse register(RegisterRequest request) {
        String hash = encoder.encode(request.password());
        return new RegisterResponse(users.register(request.username(), request.phoneNumber(),
                request.email(), hash));
    }

    public LoginResponse login(LoginRequest request) {
        var found = users.findByPhone(request.phoneNumber());
        String hash = found.map(User::passwordHash).orElse(dummyHash);
        if (!encoder.matches(request.password(), hash) || found.isEmpty()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        User user = found.orElseThrow();
        String token = tokens.issue(new AuthenticatedUser(user.userId()));
        return new LoginResponse(token, "Bearer", JwtTokenProvider.ACCESS_TOKEN_TTL.toSeconds(),
                new LoginResponse.UserInfo(user.userId(), user.username()));
    }
}
