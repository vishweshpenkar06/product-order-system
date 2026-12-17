package com.shopcore.exception;

import org.springframework.http.HttpStatus;

import java.util.List;

/** 409: one or more cart lines exceed available stock (lists every shortage). */
public class InsufficientInventoryException extends BaseApiException {

    /** Detail entry serialized into ErrorResponse.details. */
    public record StockShortage(Long productId, String productName, Integer requested, Integer available) {
    }

    private final List<StockShortage> shortages;

    public InsufficientInventoryException(List<StockShortage> shortages) {
        super(HttpStatus.CONFLICT, ErrorCode.INSUFFICIENT_INVENTORY,
                "Insufficient inventory for " + shortages.size() + " product(s)",
                shortages.stream().map(s -> (Object) s).toList());
        this.shortages = shortages;
    }

    public List<StockShortage> getShortages() {
        return shortages;
    }
}
