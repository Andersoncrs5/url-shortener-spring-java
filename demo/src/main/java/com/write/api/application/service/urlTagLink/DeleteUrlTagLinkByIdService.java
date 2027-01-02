package com.write.api.application.service.urlTagLink;

import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.ports.in.urlTagLink.DeleteUrlTagLinkByIdUseCase;
import com.write.api.ports.out.repository.IUrlTagLinkRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DeleteUrlTagLinkByIdService implements DeleteUrlTagLinkByIdUseCase {
    private final IUrlTagLinkRepository repository;
    private final CheckUrlPermissionUseCase urlPermission;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.tag.link.delete")
    public Result<Void> execute(Long id, Long userId) {
        var link = repository.findById(id).orElse(null);

        if (link == null) {
            return Result.failure(404, "Url Tag link not found");
        }

        Result<Void> permission = urlPermission.execute(link.getUrlId(), userId);
        if (permission.isFailure()) return Result.failure(permission.getErrors(), permission.getStatusCode());

        int deleted = repository.deleteById(id);

        if (deleted == 0) {
            return Result.failure(404, "Url Tag link not found");
        }

        return Result.success();
    }

}
