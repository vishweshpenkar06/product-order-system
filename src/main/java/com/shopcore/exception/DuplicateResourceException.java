package com.shopcore.exception;

import org.springframework.http.HttpStatus;

public class DuplicateResourceException extends BaseApiException {

    public DuplicateResourceException(String message) {
        super(HttpStatus.CONFLICT, ErrorCode.DUPLICATE_RESOURCE, message);
    }
}
