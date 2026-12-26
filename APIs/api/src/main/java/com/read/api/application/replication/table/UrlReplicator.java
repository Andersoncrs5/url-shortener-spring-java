package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.url.DeleteUrlByIdUseCase;
import com.read.api.application.usecase.interfaces.url.SaveUrlUseCase;
import com.read.api.domain.model.UrlModel;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UrlReplicator implements TableReplicator<UrlModel> {

    private final SaveUrlUseCase save;
    private final DeleteUrlByIdUseCase delete;

    @Override
    public String table() {
        return "urls";
    }

    @Override
    public Class<UrlModel> rowType() {
        return UrlModel.class;
    }

    @Override
    public Result<?> upsert(UrlModel row) {
        return save.execute(row);
    }

    @Override
    public Result<?> delete(UrlModel row) {
        return delete.execute(row.getId());
    }
}
