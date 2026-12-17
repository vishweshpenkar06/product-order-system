package com.shopcore.exception;

import org.springframework.http.HttpStatus;

/** Business rule violated (409). */
public class InvalidOperationException extends BaseApiException {

    public InvalidOperationException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.INVALID_OPERATION, message);
    }
}
