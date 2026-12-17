package com.shopcore.exception;

import org.springframework.http.HttpStatus;

public class AccountDisabledException extends BaseApiException {

    public AccountDisabledException() {
        super(HttpStatus.UNAUTHORIZED, ErrorCode.ACCOUNT_DISABLED, "Account is disabled");
    }
}
