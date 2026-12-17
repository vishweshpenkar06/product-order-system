package com.shopcore.exception;

import org.springframework.http.HttpStatus;

/** 403 for business-level access violations (e.g. acting on someone else's resource). */
public class AccessDeniedBusinessException extends BaseApiException {

    public AccessDeniedBusinessException(String message) {
        super(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message);
    }
}
