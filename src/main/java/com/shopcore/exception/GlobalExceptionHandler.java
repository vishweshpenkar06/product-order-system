package com.shopcore.exception;

import com.shopcore.dto.response.ErrorResponse;
import com.shopcore.dto.response.FieldErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/**
 * Maps every exception type (TRD §8) to the uniform ErrorResponse shape.
 * No stack traces or SQL ever reach the client.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BaseApiException.class)
    @ResponseBody
    public org.springframework.http.ResponseEntity<ErrorResponse> handleBase(BaseApiException ex, HttpServletRequest req) {
        log.warn("{} {} -> {}", req.getMethod(), req.getRequestURI(), ex.getCode());
        return org.springframework.http.ResponseEntity.status(ex.getStatus())
                .body(ErrorResponse.of(ex.getStatus(), ex.getCode(), ex.getMessage(),
                        req.getRequestURI(), List.of(), ex.getDetails()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<FieldErrorDetail> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::toFieldError)
                .toList();
        return ErrorResponse.of(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                "Request validation failed", req.getRequestURI(), fieldErrors, List.of());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    public ErrorResponse handleConstraint(ConstraintViolationException ex, HttpServletRequest req) {
        List<FieldErrorDetail> fieldErrors = ex.getConstraintViolations().stream()
                .map(v -> {
                    String path = v.getPropertyPath().toString();
                    String field = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
                    Object invalid = v.getInvalidValue();
                    return new FieldErrorDetail(field, v.getMessage(),
                            invalid == null ? null : String.valueOf(invalid));
                })
                .toList();
        return ErrorResponse.of(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED,
                "Request validation failed", req.getRequestURI(), fieldErrors, List.of());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ResponseBody
    public ErrorResponse handleMalformed(Exception ex, HttpServletRequest req) {
        return ErrorResponse.of(HttpStatus.BAD_REQUEST, ErrorCode.MALFORMED_REQUEST,
                "Malformed request", req.getRequestURI());
    }

    @ExceptionHandler(BadCredentialsException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ResponseBody
    public ErrorResponse handleBadCredentials(BadCredentialsException ex, HttpServletRequest req) {
        return ErrorResponse.of(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS,
                "Invalid email or password", req.getRequestURI());
    }

    @ExceptionHandler(AccountStatusException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ResponseBody
    public ErrorResponse handleAccountStatus(AccountStatusException ex, HttpServletRequest req) {
        return ErrorResponse.of(HttpStatus.UNAUTHORIZED, ErrorCode.ACCOUNT_DISABLED,
                "Account is disabled", req.getRequestURI());
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    @ResponseBody
    public ErrorResponse handleAuthentication(AuthenticationException ex, HttpServletRequest req) {
        return ErrorResponse.of(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
                "Authentication required", req.getRequestURI());
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    @ResponseBody
    public ErrorResponse handleAccessDenied(AccessDeniedException ex, HttpServletRequest req) {
        return ErrorResponse.of(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
                "Access denied", req.getRequestURI());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public ErrorResponse handleDataConflict(DataIntegrityViolationException ex, HttpServletRequest req) {
        log.warn("Data conflict on {} {}: {}", req.getMethod(), req.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return ErrorResponse.of(HttpStatus.CONFLICT, ErrorCode.DATA_CONFLICT,
                "Data conflict with existing records", req.getRequestURI());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public ErrorResponse handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest req) {
        return ErrorResponse.of(HttpStatus.CONFLICT, ErrorCode.CONCURRENT_MODIFICATION,
                "Resource was modified concurrently; please retry", req.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ResponseBody
    public ErrorResponse handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Unhandled error on {} {}", req.getMethod(), req.getRequestURI(), ex);
        return ErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR,
                "Internal server error", req.getRequestURI());
    }

    private FieldErrorDetail toFieldError(FieldError fe) {
        return new FieldErrorDetail(fe.getField(), fe.getDefaultMessage(),
                fe.getRejectedValue() == null ? null : String.valueOf(fe.getRejectedValue()));
    }

}
