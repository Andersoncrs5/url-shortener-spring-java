package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.urlTag.DeleteUrlTagByIdUseCase;
import com.read.api.application.usecase.interfaces.urlTag.SaveUrlTagUseCase;
import com.read.api.domain.model.UrlTagModel;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UrlTagReplicator implements TableReplicator<UrlTagModel> {

    private final SaveUrlTagUseCase save;
    private final DeleteUrlTagByIdUseCase delete;

    @Override
    public String table() {
        return "url_tags";
    }

    @Override
    public Class<UrlTagModel> rowType() {
        return UrlTagModel.class;
    }

    @Override
    public Result<?> upsert(UrlTagModel row) {
        return save.execute(row);
    }

    @Override
    public Result<?> delete(UrlTagModel row) {
        return delete.execute(row.getId());
    }
}
