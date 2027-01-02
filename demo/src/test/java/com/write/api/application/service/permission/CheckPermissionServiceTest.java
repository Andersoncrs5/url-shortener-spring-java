package com.write.api.application.service.permission;

import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.UrlModel;
import com.write.api.ports.out.repository.IUrlRepository;
import com.write.api.ports.out.repository.IUserRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckPermissionServiceTest {

    @Mock
    private IUserRoleRepository userRoleRepository;

    @Mock
    private IUrlRepository urlRepository;

    private CheckUrlPermissionService service;

    @BeforeEach
    void setup() {
        service = new CheckUrlPermissionService(urlRepository, new CheckOwnerPermissionService(userRoleRepository));
    }

    @Test
    void shouldAllowTheOwner() {
        givenUrlOf(1L);

        assertThat(service.execute(10L, 1L).isSuccess()).isTrue();
        verifyNoInteractions(userRoleRepository);
    }

    @Test
    void shouldAllowAnAdmin() {
        givenUrlOf(1L);
        when(userRoleRepository.findRoleByUserId(2L)).thenReturn(List.of("ADMIN"));

        assertThat(service.execute(10L, 2L).isSuccess()).isTrue();
    }

    @Test
    void shouldDenyAnotherUser() {
        givenUrlOf(1L);
        when(userRoleRepository.findRoleByUserId(2L)).thenReturn(List.of("USER"));

        Result<Void> result = service.execute(10L, 2L);

        assertThat(result.getStatusCode()).isEqualTo(403);
        assertThat(result.getMessage()).isEqualTo("You do not have permission to manage this URL");
    }

    @Test
    void shouldReturn404WhenUrlDoesNotExist() {
        when(urlRepository.findById(10L)).thenReturn(Optional.empty());

        assertThat(service.execute(10L, 2L).getStatusCode()).isEqualTo(404);
    }

    private void givenUrlOf(Long ownerId) {
        UrlModel url = new UrlModel();
        url.setUserId(ownerId);

        when(urlRepository.findById(10L)).thenReturn(Optional.of(url));
    }
}
