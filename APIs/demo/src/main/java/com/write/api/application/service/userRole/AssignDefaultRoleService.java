package com.write.api.application.service.userRole;

import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.RoleModel;
import com.write.api.core.domain.model.UserRoleModel;
import com.write.api.core.domain.security.Role;
import com.write.api.ports.in.userRole.AssignDefaultRoleUseCase;
import com.write.api.ports.out.repository.IRoleRepository;
import com.write.api.ports.out.repository.IUserRoleRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AssignDefaultRoleService implements AssignDefaultRoleUseCase {

    private final IRoleRepository roles;
    private final IUserRoleRepository userRoles;

    @Override
    @ResultTransaction
    public Result<Void> execute(Long userId) {
        RoleModel role = roles.findByNameIgnoreCase(Role.USER.name()).orElse(null);
        if (role == null) return Result.failure(500, "Default role not found");
        if (userRoles.existsByRoleIdAndUserId(role.getId(), userId)) return Result.success();

        UserRoleModel link = new UserRoleModel();
        link.setUserId(userId);
        link.setRoleId(role.getId());
        userRoles.insert(link);

        return Result.success();
    }
}
