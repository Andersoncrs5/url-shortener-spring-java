package com.read.api.application.usecase.impl.role;

import com.read.api.domain.model.RoleModel;
import com.read.api.domain.repository.UserRepository;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.role.DeleteRoleByIdUseCase;
import com.read.api.domain.repository.RoleRepository;
import com.read.api.infrastructure.tx.ResultTransaction;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class DeleteRoleByIdUseCaseImpl implements DeleteRoleByIdUseCase {

    private final RoleRepository repository;
    private final UserRepository users;

    @Override
    @ResultTransaction
    @Retry(name = "delete")
    @ObservedMetric("role.delete.id")
    public Result<Void> execute(Long id) {
        RoleModel role = repository.findById(id).orElse(null);
        if (role == null) return Result.failure(404, "Role not found");

        users.dropRole(role.getName());
        repository.deleteById(id);
        return Result.success();
    }
}
