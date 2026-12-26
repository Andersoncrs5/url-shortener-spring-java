package com.read.api.api.controller.user;

import com.read.api.api.controller.base.PageRequestDTO;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserPageRequestDTO extends PageRequestDTO {

    @NotNull
    private UserOrderBy orderBy = UserOrderBy.CREATED_AT;

    @Override
    protected String sortField() {
        return orderBy.getField();
    }
}
