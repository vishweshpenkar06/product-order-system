package com.shopcore.mapper;

import com.shopcore.dto.response.AddressResponse;
import com.shopcore.entity.Address;
import org.springframework.stereotype.Component;

@Component
public class AddressMapper {
    public AddressResponse toResponse(Address a) {
        return new AddressResponse(a.getId(), a.getFullName(), a.getLine1(), a.getLine2(),
                a.getCity(), a.getState(), a.getPostalCode(), a.getCountry(), a.getPhone(), a.getIsDefault());
    }
}
