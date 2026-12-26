package com.read.api.domain.model.base;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class BaseModel {
    Long id;
    Long version;

    /** Commit da última mudança replicada, em milissegundos. */
    Long committedAt;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}