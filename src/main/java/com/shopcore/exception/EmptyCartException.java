package com.shopcore.exception;

import org.springframework.http.HttpStatus;

public class EmptyCartException extends BaseApiException {

    public EmptyCartException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.CART_EMPTY, "Cart is empty");
    }
}
