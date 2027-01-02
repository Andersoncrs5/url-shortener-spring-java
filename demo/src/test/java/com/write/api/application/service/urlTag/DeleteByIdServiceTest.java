package com.write.api.application.service.urlTag;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import com.write.api.core.domain.model.UrlTagModel;
import java.util.Optional;
import com.write.api.application.service.base.BaseServiceTest;
import com.write.api.application.shared.Result;
import com.write.api.ports.out.repository.IUrlTagRepository;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeleteByIdServiceTest extends BaseServiceTest {

    @Mock
    private IUrlTagRepository repository;

    @InjectMocks
    private DeleteByIdService service;

    @Test
    void shouldDeleteUrlTagSuccessfully() {
        when(repository.findById(1L)).thenReturn(Optional.of(new UrlTagModel()));
        when(repository.deleteById(1L))
                .thenReturn(1);

        Result<Void> result = service.execute(1L, 7L);

        assertThat(result).isNotNull();
        assertThat(result.isSuccess()).isTrue();

        verify(repository).deleteById(1L);
    }

    @Test
    void shouldReturn404WhenUrlTagNotFound() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        Result<Void> result = service.execute(999L, 7L);

        assertThat(result).isNotNull();
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getStatusCode()).isEqualTo(404);
        assertThat(result.getMessage())
                .isEqualTo("Url Tag not found");

        verify(repository, never()).deleteById(any());
    }
}