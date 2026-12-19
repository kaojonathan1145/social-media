package com.socialmedia.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.socialmedia.common.exception.ErrorCode;
import com.socialmedia.common.security.JwtAuthenticationFilter;
import com.socialmedia.common.security.JwtTokenProvider;
import com.socialmedia.presentation.dto.response.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static org.springframework.http.HttpMethod.*;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    JwtTokenProvider jwtTokenProvider(@Value("${JWT_SECRET}") String secret,
                                      @Value("${JWT_ISSUER:social-media}") String issuer) {
        return new JwtTokenProvider(secret, issuer);
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, JwtTokenProvider tokens, ObjectMapper mapper)
            throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, ex) -> {
            response.setHeader("WWW-Authenticate", "Bearer");
            writeError(mapper, response, ErrorCode.UNAUTHORIZED);
        };
        String post = "/api/posts/{id:-?[0-9]+}";
        String comments = "/api/posts/{postId:-?[0-9]+}/comments";
        return http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                // Only the header-based stateless API is exempt from CSRF.
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler((req, res, ex) -> writeError(mapper, res, ErrorCode.FORBIDDEN)))
                .addFilterBefore(new JwtAuthenticationFilter(tokens, unauthorized),
                        UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers(GET, "/api/posts", post, comments).permitAll()
                        .requestMatchers(POST, "/api/posts", comments).authenticated()
                        .requestMatchers(PUT, post).authenticated()
                        .requestMatchers(DELETE, post).authenticated()
                        .requestMatchers(GET, "/api/users/{userId:[1-9][0-9]*}").authenticated()
                        .anyRequest().denyAll())
                .build();
    }

    private static void writeError(ObjectMapper mapper, HttpServletResponse response, ErrorCode code)
            throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), ApiResponse.error(code));
    }
}
