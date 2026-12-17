package com.shopcore.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

/** Base type for all business exceptions mapped by GlobalExceptionHandler. */
@Getter
public abstract class BaseApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode code;
    private final List<Object> details;

    protected BaseApiException(HttpStatus status, ErrorCode code, String message) {
        this(status, code, message, List.of());
    }

    protected BaseApiException(HttpStatus status, ErrorCode code, String message, List<Object> details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details == null ? List.of() : details;
    }
}
