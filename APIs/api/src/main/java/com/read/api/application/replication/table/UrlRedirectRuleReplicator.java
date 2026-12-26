package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.urlRedirectRule.DeleteUrlRedirectRuleByIdUseCase;
import com.read.api.application.usecase.interfaces.urlRedirectRule.SaveUrlRedirectRuleUseCase;
import com.read.api.domain.model.UrlRedirectRuleModel;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UrlRedirectRuleReplicator implements TableReplicator<UrlRedirectRuleModel> {

    private final SaveUrlRedirectRuleUseCase save;
    private final DeleteUrlRedirectRuleByIdUseCase delete;

    @Override
    public String table() {
        return "url_redirect_rules";
    }

    @Override
    public Class<UrlRedirectRuleModel> rowType() {
        return UrlRedirectRuleModel.class;
    }

    @Override
    public Result<?> upsert(UrlRedirectRuleModel row) {
        return save.execute(row);
    }

    @Override
    public Result<?> delete(UrlRedirectRuleModel row) {
        return delete.execute(row.getId());
    }
}
