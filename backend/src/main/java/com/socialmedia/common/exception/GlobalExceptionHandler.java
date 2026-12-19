package com.socialmedia.common.exception;

import com.socialmedia.presentation.dto.response.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static com.socialmedia.common.exception.ErrorCode.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handle(Exception ex) {
        ErrorCode code = switch (ex) {
            case BusinessException business -> business.code();
            case DuplicateKeyException duplicate -> CONFLICT;
            case AuthenticationException authentication -> UNAUTHORIZED;
            case AccessDeniedException denied -> FORBIDDEN;
            case HttpMessageNotReadableException malformed -> BAD_REQUEST;
            case ConstraintViolationException invalid -> BAD_REQUEST;
            case MethodArgumentTypeMismatchException mismatch -> BAD_REQUEST;
            case ErrorResponse response -> fromStatus(response.getStatusCode().value());
            default -> INTERNAL_SERVER_ERROR;
        };
        return ResponseEntity.status(code.status()).body(ApiResponse.error(code));
    }

    private ErrorCode fromStatus(int status) {
        for (ErrorCode code : values()) {
            if (code.status().value() == status) return code;
        }
        return status >= 400 && status < 500 ? BAD_REQUEST : INTERNAL_SERVER_ERROR;
    }
}
