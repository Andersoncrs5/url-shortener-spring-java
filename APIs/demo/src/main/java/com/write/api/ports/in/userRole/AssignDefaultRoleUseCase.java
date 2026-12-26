package com.write.api.ports.in.userRole;

import com.write.api.application.shared.Result;

public interface AssignDefaultRoleUseCase {
    Result<Void> execute(Long userId);
}
