package com.write.api.ports.in.permission;

import com.write.api.application.shared.Result;

public interface CheckUrlPermissionUseCase {
    Result<Void> execute(Long urlId, Long userId);
}
