package com.shopcore.exception;

import com.shopcore.dto.response.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void handleBase_mapsStatusCodeAndDetails() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/orders/checkout");
        var ex = new InsufficientInventoryException(List.of(
                new InsufficientInventoryException.StockShortage(1L, "Mouse", 3, 1)));

        ResponseEntity<ErrorResponse> result = handler.handleBase(ex, req);

        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(result.getBody()).isNotNull();
        assertThat(result.getBody().code()).isEqualTo("INSUFFICIENT_INVENTORY");
        assertThat(result.getBody().details()).hasSize(1);
        assertThat(result.getBody().path()).isEqualTo("/api/v1/orders/checkout");
    }

    @Test
    void handleValidation_returns400WithFieldErrors() {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/register");
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Object(), "request");
        binding.addError(new FieldError("request", "email", "abc", false,
                null, null, "must be a well-formed email address"));
        var ex = new MethodArgumentNotValidException(null, binding);

        ErrorResponse result = handler.handleValidation(ex, req);

        assertThat(result.status()).isEqualTo(400);
        assertThat(result.code()).isEqualTo("VALIDATION_FAILED");
        assertThat(result.fieldErrors()).hasSize(1);
        assertThat(result.fieldErrors().get(0).field()).isEqualTo("email");
    }
}
