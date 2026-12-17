package com.shopcore.service;

import com.shopcore.dto.request.UpdateInventoryRequest;
import com.shopcore.entity.Inventory;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.repository.InventoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Stock mutations. Every write takes the pessimistic row lock so admin edits
 * serialize correctly with concurrent checkouts; stock can never go below 0.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryService {

    private final InventoryRepository inventoryRepository;

    public int getAvailable(Long productId) {
        return inventoryRepository.findByProductId(productId)
                .map(Inventory::getQuantity).orElse(0);
    }

    public List<Inventory> lowStockInventories(int threshold) {
        return inventoryRepository.findByQuantityLessThanEqualOrderByQuantityAsc(threshold);
    }

    /** Applies a SET/ADJUST update under lock; result &lt; 0 is rejected. */
    @Transactional
    public int updateInventory(Long productId, UpdateInventoryRequest request) {
        return switch (request.mode()) {
            case SET -> setQuantity(productId, request.quantity());
            case ADJUST -> adjustQuantity(productId, request.quantity());
        };
    }

    @Transactional
    public int setQuantity(Long productId, int quantity) {
        if (quantity < 0) {
            throw new InvalidOperationException("inventory cannot be negative");
        }
        Inventory inventory = lock(productId);
        inventory.setQuantity(quantity);
        return quantity;
    }

    @Transactional
    public int adjustQuantity(Long productId, int delta) {
        Inventory inventory = lock(productId);
        int result = inventory.getQuantity() + delta;
        if (result < 0) {
            throw new InvalidOperationException("inventory cannot be negative");
        }
        inventory.setQuantity(result);
        return result;
    }

    private Inventory lock(Long productId) {
        return inventoryRepository.findForUpdateByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory for product", productId));
    }
}
