package com.write.api.ports.in.permission;

import com.write.api.application.shared.Result;

public interface CheckOwnerPermissionUseCase {
    Result<Void> execute(Long ownerId, Long userId);
}
