package com.write.api.adapters.in.web.controller.provider;

import org.springframework.security.access.prepost.PreAuthorize;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import com.write.api.infrastructure.config.api.idempotent.Idempotent;
import com.write.api.adapters.in.web.controller.docs.UserControllerDocs;
import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.user.UpdateUserDTO;
import com.write.api.application.mapper.user.UserUpdateMapper;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.UserModel;
import com.write.api.infrastructure.config.security.classes.UserPrincipal;
import com.write.api.ports.in.user.DeleteByIdUserUseCase;
import com.write.api.ports.in.user.UpdateUserUseCase;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;

@RequiredArgsConstructor
@RestApiController("v1/user")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UserController implements UserControllerDocs {

    DeleteByIdUserUseCase deleteByIdUserUseCase;
    UpdateUserUseCase updateUserUseCase;
    UserUpdateMapper mapper;

    @Override
    @Idempotent
    @RateLimiter(name = "create")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseHttp<?>> delete(
            String idempotencyKey,
            UserPrincipal principal
    ) {
        var result = this.deleteByIdUserUseCase.deleteById(principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(ResponseHttp.success(null, "User deleted", idempotencyKey));
    }

    @Override
    @Idempotent
    @RateLimiter(name = "update")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseHttp<?>> update(
            String idempotencyKey,
            UserPrincipal principal,
            UpdateUserDTO dto
    ) {
        Result<UserModel> result = updateUserUseCase.update(principal.getUser(), dto);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(ResponseHttp.success(mapper.toDTO(result.getValue()), "User updated", idempotencyKey));
    }



}
