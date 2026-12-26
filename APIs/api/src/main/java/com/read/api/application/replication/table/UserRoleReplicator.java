package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.userRole.AddUserRoleLinkUseCase;
import com.read.api.application.usecase.interfaces.userRole.RemoveUserRoleLinkUseCase;
import com.read.api.domain.model.UserRoleLink;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UserRoleReplicator implements TableReplicator<UserRoleLink> {

    private final AddUserRoleLinkUseCase save;
    private final RemoveUserRoleLinkUseCase delete;

    @Override
    public String table() {
        return "user_roles";
    }

    @Override
    public Class<UserRoleLink> rowType() {
        return UserRoleLink.class;
    }

    @Override
    public Result<?> upsert(UserRoleLink row) {
        return save.execute(row.userId(), row.roleId());
    }

    @Override
    public Result<?> delete(UserRoleLink row) {
        return delete.execute(row.userId(), row.roleId());
    }
}
