package com.read.api.domain.cdc;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * TiCDC sends the column names exactly as they are in the database (snake_case).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public interface BaseCdcEvent {
    Long id();
}
