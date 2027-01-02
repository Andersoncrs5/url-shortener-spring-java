package com.write.api.application.service.urlTag;

import com.write.api.ports.in.permission.CheckOwnerPermissionUseCase;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.ports.in.urlTag.DeleteByIdUseCase;
import com.write.api.ports.out.repository.IUrlTagRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
@RequiredArgsConstructor
public class DeleteByIdService implements DeleteByIdUseCase {

    private final IUrlTagRepository repository;
    private final CheckOwnerPermissionUseCase ownerPermission;

    @Override
    @ResultTransaction
    @TrackExecutionTime("url.tag.delete")
    public Result<Void> execute(Long id, Long userId) {
        var tag = repository.findById(id).orElse(null);

        if (tag == null) {
            return Result.failure(404, "Url Tag not found");
        }

        Result<Void> permission = ownerPermission.execute(tag.getUserId(), userId);
        if (permission.isFailure()) return Result.failure(permission.getErrors(), permission.getStatusCode());

        int deleted = repository.deleteById(id);

        if (deleted == 0) {
            return Result.failure(404, "Url Tag not found");
        }

        return Result.success();
    }

}
