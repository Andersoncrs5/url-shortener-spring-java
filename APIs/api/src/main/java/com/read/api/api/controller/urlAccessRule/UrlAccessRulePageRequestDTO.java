package com.read.api.api.controller.urlAccessRule;

import com.read.api.api.controller.base.PageRequestDTO;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UrlAccessRulePageRequestDTO extends PageRequestDTO {

    @NotNull
    private UrlAccessRuleOrderBy orderBy = UrlAccessRuleOrderBy.CREATED_AT;

    @Override
    protected String sortField() {
        return orderBy.getField();
    }
}
