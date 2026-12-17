package com.shopcore.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.shopcore.exception.ErrorCode;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;

/** Uniform error body returned for every failure (API Design Brief §3.3). */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldErrorDetail> fieldErrors,
        List<Object> details) {

    public static ErrorResponse of(HttpStatus status, ErrorCode code, String message, String path) {
        return new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
                code.name(), message, path, List.of(), List.of());
    }

    public static ErrorResponse of(HttpStatus status, ErrorCode code, String message, String path,
                                   List<FieldErrorDetail> fieldErrors, List<Object> details) {
        return new ErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
                code.name(), message, path,
                fieldErrors == null ? List.of() : fieldErrors,
                details == null ? List.of() : details);
    }
}
