package com.shopcore.exception;

import org.springframework.http.HttpStatus;

public class PaymentFailedException extends BaseApiException {

    public PaymentFailedException(String message) {
        super(HttpStatus.PAYMENT_REQUIRED, ErrorCode.PAYMENT_FAILED, message);
    }
}
