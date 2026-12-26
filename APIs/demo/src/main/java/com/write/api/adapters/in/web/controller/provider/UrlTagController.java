package com.write.api.adapters.in.web.controller.provider;

import org.springframework.security.access.prepost.PreAuthorize;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import com.write.api.infrastructure.config.api.idempotent.Idempotent;
import com.write.api.adapters.in.web.controller.docs.UrlTagControllerDocs;
import com.write.api.adapters.in.web.mapper.UrlTagMapper;
import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.urlTag.CreateUrlTagDTO;
import com.write.api.application.dto.urlTag.UpdateUrlTagDTO;
import com.write.api.application.dto.urlTag.UrlTagResponseDTO;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.UrlTagModel;
import com.write.api.infrastructure.config.security.classes.UserPrincipal;
import com.write.api.ports.in.urlTag.CreateUrlTagUseCase;
import com.write.api.ports.in.urlTag.DeleteByIdUseCase;
import com.write.api.ports.in.urlTag.UpdateUrlTagUseCase;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;

@RequiredArgsConstructor
@RestApiController("v1/url-tag")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlTagController implements UrlTagControllerDocs {

    CreateUrlTagUseCase createUrlTag;
    DeleteByIdUseCase deleteById;
    UpdateUrlTagUseCase updateUrlTagUse;
    UrlTagMapper mapper;

    @Override
    @Idempotent
    @RateLimiter(name = "create")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN') and @access.tag(#dto.parentId())")
    public ResponseEntity<ResponseHttp<UrlTagResponseDTO>> create(
            CreateUrlTagDTO dto,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<UrlTagModel> result = createUrlTag.execute(dto, principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toResponse(result.getValue()),
                                "Tag created",
                                idempotencyKey
                        )
                );
    }

    @Override
    @Idempotent
    @RateLimiter(name = "delete")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN') and @access.tag(#id)")
    public ResponseEntity<ResponseHttp<?>> del(
            Long id,
            String idempotencyKey
    ) {
        Result<Void> result = this.deleteById.execute(id);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                null,
                                "Tag deleted",
                                idempotencyKey
                        )
                );
    }

    @Override
    @Idempotent
    @RateLimiter(name = "update")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN') and @access.tag(#id) and @access.tag(#dto.parentId())")
    public ResponseEntity<ResponseHttp<UrlTagResponseDTO>> update(
            Long id,
            UpdateUrlTagDTO dto,
            String idempotencyKey
    ) {
        Result<UrlTagModel> result = this.updateUrlTagUse.execute(id, dto);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toResponse(result.getValue()),
                                "Tag updated",
                                idempotencyKey
                        )
                );
    }

}
