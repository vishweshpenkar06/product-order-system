package com.shopcore.service;

import com.shopcore.dto.request.UpdateUserRoleRequest;
import com.shopcore.dto.request.UpdateUserStatusRequest;
import com.shopcore.dto.response.PageResponse;
import com.shopcore.dto.response.UserResponse;
import com.shopcore.entity.Role;
import com.shopcore.entity.User;
import com.shopcore.enums.RoleName;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.exception.ResourceNotFoundException;
import com.shopcore.mapper.UserMapper;
import com.shopcore.repository.RoleRepository;
import com.shopcore.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SUPER_ADMIN user governance (PRD F-30..F-32, BR-8 lock-out protection). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper userMapper;

    public PageResponse<UserResponse> search(RoleName role, Boolean enabled, String q, Pageable pageable) {
        String query = q == null || q.isBlank() ? null : q;
        Page<User> page = userRepository.search(role, enabled, query, pageable);
        return PageResponse.from(page, page.getContent().stream().map(userMapper::toResponse).toList());
    }

    public UserResponse getById(Long id) {
        return userMapper.toResponse(getUser(id));
    }

    /** A super admin cannot demote themselves, and the last SUPER_ADMIN cannot be demoted. */
    @Transactional
    public UserResponse changeRole(Long callerId, Long targetId, UpdateUserRoleRequest request) {
        User target = getUser(targetId);
        RoleName newRole = request.role();
        if (callerId.equals(targetId) && newRole != target.getRole().getName()) {
            throw new InvalidOperationException("You cannot change your own role");
        }
        if (target.getRole().getName() == RoleName.SUPER_ADMIN && newRole != RoleName.SUPER_ADMIN
                && userRepository.countByRole_Name(RoleName.SUPER_ADMIN) <= 1) {
            throw new InvalidOperationException("The last SUPER_ADMIN cannot be demoted");
        }
        Role role = roleRepository.findByName(newRole)
                .orElseThrow(() -> new ResourceNotFoundException("Role", newRole));
        target.setRole(role);
        return userMapper.toResponse(target);
    }

    /** A super admin cannot disable themselves, nor the last SUPER_ADMIN. */
    @Transactional
    public UserResponse changeStatus(Long callerId, Long targetId, UpdateUserStatusRequest request) {
        User target = getUser(targetId);
        if (callerId.equals(targetId) && !request.enabled()) {
            throw new InvalidOperationException("You cannot disable your own account");
        }
        if (!request.enabled() && target.getRole().getName() == RoleName.SUPER_ADMIN
                && userRepository.countByRole_Name(RoleName.SUPER_ADMIN) <= 1) {
            throw new InvalidOperationException("The last SUPER_ADMIN cannot be disabled");
        }
        target.setEnabled(request.enabled());
        return userMapper.toResponse(target);
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
    }
}
