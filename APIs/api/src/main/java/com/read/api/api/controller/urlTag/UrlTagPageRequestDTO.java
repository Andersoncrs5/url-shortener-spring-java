package com.read.api.api.controller.urlTag;

import com.read.api.api.controller.base.PageRequestDTO;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UrlTagPageRequestDTO extends PageRequestDTO {

    @NotNull
    private UrlTagOrderBy orderBy = UrlTagOrderBy.CREATED_AT;

    @Override
    protected String sortField() {
        return orderBy.getField();
    }
}
