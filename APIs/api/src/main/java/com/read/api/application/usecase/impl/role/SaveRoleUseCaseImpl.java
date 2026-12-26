package com.read.api.application.usecase.impl.role;

import io.github.resilience4j.retry.annotation.Retry;
import com.read.api.application.usecase.base.UseCase;
import com.read.api.application.usecase.interfaces.role.SaveRoleUseCase;
import com.read.api.domain.model.RoleModel;
import com.read.api.domain.repository.RoleRepository;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;

@UseCase
@RequiredArgsConstructor
public class SaveRoleUseCaseImpl implements SaveRoleUseCase {

    private final RoleRepository repository;

    @Override
    @Retry(name = "save")
    @ObservedMetric("role.save")
    public Result<RoleModel> execute(RoleModel role) {
        repository.replicate(role);
        return Result.success(role);
    }
}
