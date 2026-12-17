package com.shopcore.controller;

import com.shopcore.dto.request.AddressRequest;
import com.shopcore.dto.response.AddressResponse;
import com.shopcore.service.AddressService;
import com.shopcore.util.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@Tag(name = "Addresses", description = "Saved delivery addresses (caller-scoped)")
@RestController
@RequestMapping("/api/v1/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @Operation(summary = "List my addresses")
    @GetMapping
    public List<AddressResponse> list() {
        return addressService.list(SecurityUtils.currentUserId());
    }

    @Operation(summary = "Add address")
    @PostMapping
    public ResponseEntity<AddressResponse> create(@Valid @RequestBody AddressRequest request) {
        AddressResponse created = addressService.create(SecurityUtils.currentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .location(URI.create("/api/v1/addresses/" + created.id()))
                .body(created);
    }

    @Operation(summary = "Update my address")
    @PutMapping("/{id}")
    public AddressResponse update(@PathVariable Long id, @Valid @RequestBody AddressRequest request) {
        return addressService.update(SecurityUtils.currentUserId(), id, request);
    }

    @Operation(summary = "Delete my address")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        addressService.delete(SecurityUtils.currentUserId(), id);
        return ResponseEntity.noContent().build();
    }
}
