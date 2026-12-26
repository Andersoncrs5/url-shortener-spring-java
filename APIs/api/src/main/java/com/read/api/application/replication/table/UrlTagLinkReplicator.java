package com.read.api.application.replication.table;

import com.read.api.application.replication.TableReplicator;
import com.read.api.application.usecase.interfaces.urlTagLink.AddUrlTagLinkUseCase;
import com.read.api.application.usecase.interfaces.urlTagLink.RemoveUrlTagLinkUseCase;
import com.read.api.domain.model.UrlTagLink;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class UrlTagLinkReplicator implements TableReplicator<UrlTagLink> {

    private final AddUrlTagLinkUseCase save;
    private final RemoveUrlTagLinkUseCase delete;

    @Override
    public String table() {
        return "url_tag_links";
    }

    @Override
    public Class<UrlTagLink> rowType() {
        return UrlTagLink.class;
    }

    @Override
    public Result<?> upsert(UrlTagLink row) {
        return save.execute(row.urlId(), row.tagId());
    }

    @Override
    public Result<?> delete(UrlTagLink row) {
        return delete.execute(row.urlId(), row.tagId());
    }
}
