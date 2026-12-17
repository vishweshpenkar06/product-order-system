package com.shopcore.service;

import com.shopcore.dto.request.UpdateUserRoleRequest;
import com.shopcore.dto.request.UpdateUserStatusRequest;
import com.shopcore.entity.Role;
import com.shopcore.entity.User;
import com.shopcore.enums.RoleName;
import com.shopcore.exception.InvalidOperationException;
import com.shopcore.mapper.UserMapper;
import com.shopcore.repository.RoleRepository;
import com.shopcore.repository.UserRepository;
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
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock RoleRepository roleRepository;

    UserService service;
    User superAdmin;
    User normal;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, roleRepository, new UserMapper());
        superAdmin = User.builder().id(1L).name("SA").email("sa@example.com").enabled(true)
                .role(Role.builder().id(3L).name(RoleName.SUPER_ADMIN).build()).build();
        normal = User.builder().id(2L).name("N").email("n@example.com").enabled(true)
                .role(Role.builder().id(1L).name(RoleName.USER).build()).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(superAdmin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(normal));
        when(roleRepository.findByName(RoleName.ADMIN))
                .thenReturn(Optional.of(Role.builder().id(2L).name(RoleName.ADMIN).build()));
        when(roleRepository.findByName(RoleName.USER))
                .thenReturn(Optional.of(Role.builder().id(1L).name(RoleName.USER).build()));
    }

    @Test
    void changeRole_selfDemotion_throwsInvalidOperation() {
        assertThatThrownBy(() -> service.changeRole(1L, 1L, new UpdateUserRoleRequest(RoleName.ADMIN)))
                .isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void changeRole_lastSuperAdminDemotion_throwsInvalidOperation() {
        when(userRepository.countByRole_Name(RoleName.SUPER_ADMIN)).thenReturn(1L);
        assertThatThrownBy(() -> service.changeRole(99L, 1L, new UpdateUserRoleRequest(RoleName.USER)))
                .isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void changeStatus_selfDisable_throwsInvalidOperation() {
        assertThatThrownBy(() -> service.changeStatus(1L, 1L, new UpdateUserStatusRequest(false)))
                .isInstanceOf(InvalidOperationException.class);
    }

    @Test
    void changeRole_normalUser_promotesToAdmin() {
        var result = service.changeRole(1L, 2L, new UpdateUserRoleRequest(RoleName.ADMIN));
        assertThat(result.role()).isEqualTo(RoleName.ADMIN);
    }

    @Test
    void changeStatus_otherUser_disablesAccount() {
        var result = service.changeStatus(1L, 2L, new UpdateUserStatusRequest(false));
        assertThat(result.enabled()).isFalse();
    }
}
