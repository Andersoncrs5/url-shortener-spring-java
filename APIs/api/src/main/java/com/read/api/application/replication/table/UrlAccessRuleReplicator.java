package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.urlAccessRule.DeleteUrlAccessRuleByIdUseCase;
import com.read.api.application.usecase.interfaces.urlAccessRule.SaveUrlAccessRuleUseCase;
import com.read.api.domain.model.UrlAccessRuleModel;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UrlAccessRuleReplicator implements TableReplicator<UrlAccessRuleModel> {

    private final SaveUrlAccessRuleUseCase save;
    private final DeleteUrlAccessRuleByIdUseCase delete;

    @Override
    public String table() {
        return "url_access_rule";
    }

    @Override
    public Class<UrlAccessRuleModel> rowType() {
        return UrlAccessRuleModel.class;
    }

    @Override
    public Result<?> upsert(UrlAccessRuleModel row) {
        return save.execute(row);
    }

    @Override
    public Result<?> delete(UrlAccessRuleModel row) {
        return delete.execute(row.getId());
    }
}
