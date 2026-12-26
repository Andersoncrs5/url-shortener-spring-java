package com.write.api.adapters.in.web.controller.provider;

import com.write.api.infrastructure.config.api.idempotent.Idempotent;
import com.write.api.adapters.in.web.shared.annotations.security.RequireAdmin;
import com.write.api.adapters.in.web.controller.docs.ApiKeyControllerDocs;
import com.write.api.adapters.in.web.mapper.ApiKeyMapper;
import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.apiKey.ApiKeyDTO;
import com.write.api.application.dto.apiKey.CreateApiKeyDTO;
import com.write.api.application.dto.apiKey.UpdateApiKeyDTO;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.ApiKeyModel;
import com.write.api.infrastructure.config.security.classes.UserPrincipal;
import com.write.api.ports.in.apiKey.CreateApiKeyUseCase;
import com.write.api.ports.in.apiKey.DeleteApiKeyUseCase;
import com.write.api.ports.in.apiKey.UpdateApiKeyUseCase;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;

@RequiredArgsConstructor
@RestApiController("v1/api-key")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ApiKeyController implements ApiKeyControllerDocs {

    CreateApiKeyUseCase createApiKey;
    DeleteApiKeyUseCase deleteApiKey;
    UpdateApiKeyUseCase updateApiKey;
    ApiKeyMapper mapper;

    @Idempotent
    @RateLimiter(name = "create")
    @RequireAdmin
    public ResponseEntity<ResponseHttp<String>> create(
            CreateApiKeyDTO dto,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<String> result = createApiKey.execute(dto, principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                result.getValue(),
                                "Api key created",
                                idempotencyKey
                        )
                );
    }

    @Idempotent
    @RateLimiter(name = "update")
    @RequireAdmin
    public ResponseEntity<ResponseHttp<ApiKeyDTO>> update(
            Long id,
            UpdateApiKeyDTO dto,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<ApiKeyModel> result = updateApiKey.execute(dto, id, principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toDTO(result.getValue()),
                                "Api key updated",
                                idempotencyKey
                        )
                );
    }

    @Idempotent
    @RateLimiter(name = "delete")
    @RequireAdmin
    public ResponseEntity<ResponseHttp<Void>> delete(
            Long id,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<Void> result = deleteApiKey.execute(id, principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                null,
                                "Api key deleted",
                                idempotencyKey
                        )
                );
    }

}
