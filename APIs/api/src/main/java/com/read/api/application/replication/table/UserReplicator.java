package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.user.DeleteByIdUserUseCase;
import com.read.api.application.usecase.interfaces.user.SaveUserUseCase;
import com.read.api.domain.model.UserModel;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UserReplicator implements TableReplicator<UserModel> {

    private final SaveUserUseCase save;
    private final DeleteByIdUserUseCase delete;

    @Override
    public String table() {
        return "users";
    }

    @Override
    public Class<UserModel> rowType() {
        return UserModel.class;
    }

    @Override
    public Result<?> upsert(UserModel row) {
        return save.execute(row);
    }

    @Override
    public Result<?> delete(UserModel row) {
        return delete.execute(row.getId());
    }
}
