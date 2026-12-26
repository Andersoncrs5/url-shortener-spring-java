package com.write.api.application.service.auth;

import java.time.LocalDateTime;
import com.write.api.core.domain.service.TokenHasher;
import com.write.api.application.dto.auth.AuthTokenResponseDTO;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.infrastructure.config.security.jwt.TokenService;
import com.write.api.core.domain.model.UserModel;
import com.write.api.ports.in.auth.RefreshTokenUseCase;
import com.write.api.ports.out.repository.IUserRepository;
import com.write.api.shared.tx.ResultTransaction;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class RefreshTokenService implements RefreshTokenUseCase {

    IUserRepository repository;
    TokenService service;

    @Override
    @ResultTransaction
    @TrackExecutionTime("auth.refresh.token")
    public Result<AuthTokenResponseDTO> execute(String refreshToken) {
        Result<String> validated = this.service.validateTokenV2(refreshToken);
        if (validated.isFailure()) return Result.failure(validated.getStatusCode(), validated.getMessage());

        UserModel user = this.repository.findByRefreshToken(TokenHasher.sha256(refreshToken)).orElse(null);

        if (user == null) return Result.failure(401, "Token inválido.");

        if (!validated.getValue().equals(user.getId().toString())) {
            return Result.failure(401, "Token mismatch");
        }

        if (!user.isActive() || user.isBlocked(LocalDateTime.now())) {
            return Result.failure(401, "Access denied");
        }

        AuthTokenResponseDTO tokens = this.service.createTokens(user);

        user.setRefreshToken(TokenHasher.sha256(tokens.refreshToken()));
        repository.save(user);

        log.info("User {} refreshed the session", user.getId());
        return Result.success(tokens);
    }

}
