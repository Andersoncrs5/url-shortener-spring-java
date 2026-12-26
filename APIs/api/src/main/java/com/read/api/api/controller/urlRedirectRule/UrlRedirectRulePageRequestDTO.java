package com.read.api.api.controller.urlRedirectRule;

import com.read.api.api.controller.base.PageRequestDTO;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UrlRedirectRulePageRequestDTO extends PageRequestDTO {

    @NotNull
    private UrlRedirectRuleOrderBy orderBy = UrlRedirectRuleOrderBy.CREATED_AT;

    @Override
    protected String sortField() {
        return orderBy.getField();
    }
}
