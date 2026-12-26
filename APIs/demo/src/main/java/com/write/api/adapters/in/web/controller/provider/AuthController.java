package com.write.api.adapters.in.web.controller.provider;

import com.write.api.application.dto.auth.RefreshTokenDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import com.write.api.adapters.in.web.controller.docs.AuthControllerDocs;
import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.auth.AuthTokenResponseDTO;
import com.write.api.application.dto.user.CreateUserDTO;
import com.write.api.application.dto.user.LoginUserDTO;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.UserModel;
import com.write.api.infrastructure.config.api.idempotent.Idempotent;
import com.write.api.infrastructure.config.security.classes.UserPrincipal;
import com.write.api.ports.in.auth.LoginUserUseCase;
import com.write.api.ports.in.auth.LogoutAuthUseCase;
import com.write.api.ports.in.auth.RefreshTokenUseCase;
import com.write.api.ports.in.auth.RegisterUserUseCase;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;

@RequiredArgsConstructor
@RestApiController("v1/auth")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthController implements AuthControllerDocs {

    LoginUserUseCase loginUserUseCase;
    RegisterUserUseCase registerUserUseCase;
    LogoutAuthUseCase logoutAuthService;
    RefreshTokenUseCase refreshTokenUseCase;
    @Idempotent
    @RateLimiter(name = "logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ResponseHttp<?>> logout(
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<UserModel> result = logoutAuthService.execute(principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.ok(
                ResponseHttp.success(null, "Logout success", idempotencyKey)
        );
    }

    @Override
    @RateLimiter(name = "login")
    public ResponseEntity<ResponseHttp<AuthTokenResponseDTO>> login(
            LoginUserDTO dto,
            String idempotencyKey
    ) {
        Result<AuthTokenResponseDTO> result = loginUserUseCase.login(dto);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.ok(
                ResponseHttp.success(result.getValue(), "Login success", idempotencyKey)
        );
    }

    @Override
    @RateLimiter(name = "create")
    public ResponseEntity<ResponseHttp<AuthTokenResponseDTO>> register(
            CreateUserDTO dto,
            String idempotencyKey
    ) {
        Result<AuthTokenResponseDTO> result = registerUserUseCase.execute(dto);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(201)
                .body(ResponseHttp.success(result.getValue(), "User created", idempotencyKey));
    }

    @Override
    @RateLimiter(name = "refresh-token")
    public ResponseEntity<ResponseHttp<?>> refreshToken(
            RefreshTokenDTO dto,
            String idempotencyKey
    ) {
        Result<AuthTokenResponseDTO> result = this.refreshTokenUseCase.execute(dto.refreshToken());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity
            .status(200)
            .body(
                ResponseHttp.success(
                    result.getValue(),
                    "Tokens created",
                    idempotencyKey
                )
            );
    }

}