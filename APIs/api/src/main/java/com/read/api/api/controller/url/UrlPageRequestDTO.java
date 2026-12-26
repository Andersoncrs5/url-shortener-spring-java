package com.read.api.api.controller.url;

import com.read.api.api.controller.base.PageRequestDTO;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UrlPageRequestDTO extends PageRequestDTO {

    @NotNull
    private UrlOrderBy orderBy = UrlOrderBy.CREATED_AT;

    @Override
    protected String sortField() {
        return orderBy.getField();
    }
}
