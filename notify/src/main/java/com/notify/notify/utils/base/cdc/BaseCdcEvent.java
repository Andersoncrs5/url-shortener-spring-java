package com.notify.notify.utils.base.cdc;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/**
 * TiCDC sends the columns with the names of the database (snake_case).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public interface BaseCdcEvent {
    Long id();
}
