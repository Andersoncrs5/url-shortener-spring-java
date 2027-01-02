package com.write.api.application.service.permission;

import com.write.api.application.shared.Result;
import com.write.api.ports.in.permission.CheckOwnerPermissionUseCase;
import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.write.api.ports.out.repository.IUrlRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CheckUrlPermissionService implements CheckUrlPermissionUseCase {

    IUrlRepository urlRepository;
    CheckOwnerPermissionUseCase ownerPermission;

    @Override
    public Result<Void> execute(Long urlId, Long userId) {
        var url = urlRepository.findById(urlId).orElse(null);

        if (url == null) {
            return Result.failure(404, "Url not found");
        }

        Result<Void> permission = ownerPermission.execute(url.getUserId(), userId);

        if (permission.isFailure() && permission.getStatusCode() == 403) {
            return Result.failure(403, "You do not have permission to manage this URL");
        }

        return permission;
    }
}
