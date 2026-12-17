package com.shopcore.exception;

import org.springframework.http.HttpStatus;

public class ProductDisabledException extends BaseApiException {

    public ProductDisabledException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.PRODUCT_DISABLED, message);
    }
}
