package com.write.api.application.service.permission;

import com.write.api.application.shared.Result;
import com.write.api.ports.in.permission.CheckOwnerPermissionUseCase;
import com.write.api.ports.out.repository.IUserRoleRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Only the owner or an admin can manage a resource.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class CheckOwnerPermissionService implements CheckOwnerPermissionUseCase {

    IUserRoleRepository userRoleRepository;

    @Override
    public Result<Void> execute(Long ownerId, Long userId) {
        if (userId == null) {
            return Result.failure(401, "Access denied");
        }

        if (userId.equals(ownerId)) return Result.success();

        List<String> roles = userRoleRepository.findRoleByUserId(userId);

        if (roles.contains("ADMIN") || roles.contains("SUPER_ADMIN")) return Result.success();

        return Result.failure(403, "You do not have permission to manage this resource");
    }
}
