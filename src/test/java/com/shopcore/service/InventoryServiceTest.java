package com.shopcore.service;

import com.shopcore.dto.request.UpdateInventoryRequest;
import com.shopcore.entity.Inventory;
import com.shopcore.enums.InventoryMode;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.repository.InventoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InventoryServiceTest {

    @Mock InventoryRepository inventoryRepository;

    InventoryService service;
    Inventory inventory;

    @BeforeEach
    void setUp() {
        service = new InventoryService(inventoryRepository);
        inventory = Inventory.builder().id(1L).quantity(10).version(0L).build();
        when(inventoryRepository.findForUpdateByProductId(7L)).thenReturn(Optional.of(inventory));
    }

    @Test
    void setQuantity_negative_throwsAndKeepsStock() {
        assertThatThrownBy(() -> service.setQuantity(7L, -1))
                .isInstanceOf(InvalidOperationException.class);
        assertThat(inventory.getQuantity()).isEqualTo(10);
    }

    @Test
    void adjustQuantity_belowZero_throwsAndKeepsStock() {
        assertThatThrownBy(() -> service.adjustQuantity(7L, -11))
                .isInstanceOf(InvalidOperationException.class);
        assertThat(inventory.getQuantity()).isEqualTo(10);
    }

    @Test
    void adjustQuantity_positive_addsDelta() {
        assertThat(service.adjustQuantity(7L, 5)).isEqualTo(15);
    }

    @Test
    void updateInventory_setMode_replacesQuantity() {
        assertThat(service.updateInventory(7L, new UpdateInventoryRequest(InventoryMode.SET, 3))).isEqualTo(3);
    }

    @Test
    void updateInventory_adjustMode_appliesDelta() {
        assertThat(service.updateInventory(7L, new UpdateInventoryRequest(InventoryMode.ADJUST, -4))).isEqualTo(6);
    }
}
