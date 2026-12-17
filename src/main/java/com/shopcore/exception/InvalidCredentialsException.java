package com.shopcore.exception;

import org.springframework.http.HttpStatus;

public class InvalidCredentialsException extends BaseApiException {

    public InvalidCredentialsException(String message) {
        super(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, message);
    }
}
