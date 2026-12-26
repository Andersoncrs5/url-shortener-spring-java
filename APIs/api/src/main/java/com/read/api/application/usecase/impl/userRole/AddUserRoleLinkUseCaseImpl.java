package com.read.api.application.usecase.impl.userRole;

import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.userRole.AddUserRoleLinkUseCase;
import com.read.api.domain.model.RoleModel;
import com.read.api.domain.repository.RoleRepository;
import com.read.api.domain.repository.UserRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class AddUserRoleLinkUseCaseImpl implements AddUserRoleLinkUseCase {

    private final UserRepository users;
    private final RoleRepository roles;

    @Override
    @Retry(name = "insert")
    @ObservedMetric("user.role.link.add")
    public Result<Void> execute(Long userId, Long roleId) {
        String name = roles.findById(roleId).map(RoleModel::getName).orElse(null);
        if (name == null) return Result.failure("Role not found", 404);

        users.addRole(userId, name);
        return Result.success();
    }
}
