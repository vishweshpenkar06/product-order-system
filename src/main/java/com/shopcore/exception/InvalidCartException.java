package com.shopcore.exception;

import com.shopcore.dto.response.CartIssue;
import org.springframework.http.HttpStatus;

import java.util.List;

/** 422: cart contains blocking issues (disabled/missing product) at checkout. */
public class InvalidCartException extends BaseApiException {

    private final List<CartIssue> issues;

    public InvalidCartException(List<CartIssue> issues) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCode.INVALID_CART,
                "Cart validation failed with " + issues.size() + " blocking issue(s)",
                issues.stream().map(i -> (Object) i).toList());
        this.issues = issues;
    }

    public List<CartIssue> getIssues() {
        return issues;
    }
}
