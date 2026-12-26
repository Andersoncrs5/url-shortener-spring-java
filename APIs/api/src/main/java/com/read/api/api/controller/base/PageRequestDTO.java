package com.read.api.api.controller.base;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Paginação comum às listagens. O id desempata a ordem, para que uma linha não apareça em duas páginas. */
@Getter
@Setter
public abstract class PageRequestDTO {

    private static final int MAX_SIZE = 100;

    @NotNull
    @Min(value = 0, message = "Page must not be negative")
    private Integer page = 0;

    @NotNull
    @Min(value = 1, message = "Size must be at least 1")
    @Max(value = MAX_SIZE, message = "Size must be at most 100")
    private Integer size = 30;

    @NotNull
    private Sort.Direction direction = Sort.Direction.DESC;

    protected abstract String sortField();

    public Pageable toPageable() {
        return PageRequest.of(page, size, Sort.by(direction, sortField()).and(Sort.by(Sort.Direction.DESC, "id")));
    }
}
