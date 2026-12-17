package com.shopcore.service;

import com.shopcore.dto.request.AddressRequest;
import com.shopcore.dto.response.AddressResponse;
import com.shopcore.entity.Address;
import com.shopcore.entity.User;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.AddressMapper;
import com.shopcore.repository.AddressRepository;
import com.shopcore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Caller-scoped address CRUD. Other users' addresses look like 404s. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final AddressMapper addressMapper;

    public List<AddressResponse> list(Long userId) {
        return addressRepository.findByUser_IdOrderByIsDefaultDescIdAsc(userId).stream()
                .map(addressMapper::toResponse)
                .toList();
    }

    @Transactional
    public AddressResponse create(Long userId, AddressRequest request) {
        User user = getUser(userId);
        boolean makeDefault = Boolean.TRUE.equals(request.isDefault())
                || addressRepository.findByUser_IdOrderByIsDefaultDescIdAsc(userId).isEmpty();
        if (makeDefault) {
            addressRepository.clearDefaults(userId);
        }
        Address saved = addressRepository.save(Address.builder()
                .user(user)
                .fullName(request.fullName())
                .line1(request.line1())
                .line2(request.line2())
                .city(request.city())
                .state(request.state())
                .postalCode(request.postalCode())
                .country(request.country())
                .phone(request.phone())
                .isDefault(makeDefault)
                .build());
        return addressMapper.toResponse(saved);
    }

    @Transactional
    public AddressResponse update(Long userId, Long id, AddressRequest request) {
        Address address = getOwned(userId, id);
        if (Boolean.TRUE.equals(request.isDefault()) && !Boolean.TRUE.equals(address.getIsDefault())) {
            addressRepository.clearDefaults(userId);
            address.setIsDefault(true);
        } else if (request.isDefault() != null) {
            address.setIsDefault(request.isDefault());
        }
        address.setFullName(request.fullName());
        address.setLine1(request.line1());
        address.setLine2(request.line2());
        address.setCity(request.city());
        address.setState(request.state());
        address.setPostalCode(request.postalCode());
        address.setCountry(request.country());
        address.setPhone(request.phone());
        return addressMapper.toResponse(address);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        addressRepository.delete(getOwned(userId, id));
    }

    public Address getOwned(Long userId, Long id) {
        return addressRepository.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", id));
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
    }
}
