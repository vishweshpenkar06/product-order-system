package com.shopcore.service;

import com.shopcore.enums.PaymentMethod;
import com.shopcore.enums.PaymentStatus;
import com.shopcore.exception.PaymentFailedException;
import org.springframework.stereotype.Service;

/**
 * Simulated payment (PRD BR-9, no gateway): COD stays PENDING; MOCK_CARD succeeds
 * (PAID) unless simulatePaymentFailure=true, which throws and rolls back checkout.
 */
@Service
public class PaymentService {

    public PaymentStatus pay(PaymentMethod method, boolean simulateFailure) {
        if (method == PaymentMethod.MOCK_CARD && simulateFailure) {
            throw new PaymentFailedException("Payment failed (simulated)");
        }
        return method == PaymentMethod.MOCK_CARD ? PaymentStatus.PAID : PaymentStatus.PENDING;
    }
}
