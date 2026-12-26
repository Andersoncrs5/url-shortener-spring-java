package com.read.api.api.controller.deadLetterEvent;

import com.read.api.api.controller.base.PageRequestDTO;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DeadLetterEventPageRequestDTO extends PageRequestDTO {

    @NotNull
    private DeadLetterEventOrderBy orderBy = DeadLetterEventOrderBy.CREATED_AT;

    @Override
    protected String sortField() {
        return orderBy.getField();
    }
}
