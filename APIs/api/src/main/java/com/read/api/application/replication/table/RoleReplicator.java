package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.role.DeleteRoleByIdUseCase;
import com.read.api.application.usecase.interfaces.role.SaveRoleUseCase;
import com.read.api.domain.model.RoleModel;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class RoleReplicator implements TableReplicator<RoleModel> {

    private final SaveRoleUseCase save;
    private final DeleteRoleByIdUseCase delete;

    @Override
    public String table() {
        return "roles";
    }

    @Override
    public Class<RoleModel> rowType() {
        return RoleModel.class;
    }

    @Override
    public Result<?> upsert(RoleModel row) {
        return save.execute(row);
    }

    @Override
    public Result<?> delete(RoleModel row) {
        return delete.execute(row.getId());
    }
}
