package com.write.api.adapters.in.web.controller.provider;

import org.springframework.security.access.prepost.PreAuthorize;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import com.write.api.infrastructure.config.api.idempotent.Idempotent;
import com.write.api.adapters.in.web.controller.docs.UrlRedirectRuleControllerDocs;
import com.write.api.adapters.in.web.mapper.UrlRedirectRuleMapper;
import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.urlRedirectRule.CreateUrlRedirectRuleDTO;
import com.write.api.application.dto.urlRedirectRule.UpdateUrlRedirectRuleDTO;
import com.write.api.application.dto.urlRedirectRule.UrlRedirectRuleDTO;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.UrlRedirectRuleModel;
import com.write.api.ports.in.urlRedirectRule.CreateUrlRedirectRuleUseCase;
import com.write.api.ports.in.urlRedirectRule.DeleteUrlRedirectRuleUseCase;
import com.write.api.ports.in.urlRedirectRule.UpdateUrlRedirectRuleUseCase;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;

@RequiredArgsConstructor
@RestApiController("v1/url-redirect-rule")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlRedirectRuleController implements UrlRedirectRuleControllerDocs {

    CreateUrlRedirectRuleUseCase createUrlRedirectRule;
    UpdateUrlRedirectRuleUseCase updateUrlRedirectRule;
    DeleteUrlRedirectRuleUseCase deleteUrlRedirectRule;
    UrlRedirectRuleMapper mapper;

    @Override
    @Idempotent
    @RateLimiter(name = "update")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN') and @access.redirectRule(#id)")
    public ResponseEntity<ResponseHttp<UrlRedirectRuleDTO>> update(
            Long id,
            UpdateUrlRedirectRuleDTO dto,
            String idempotencyKey
    ) {
        Result<UrlRedirectRuleModel> result = updateUrlRedirectRule.execute(id, dto);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toDTO(result.getValue()),
                                "Rule updated",
                                idempotencyKey
                        )
                );
    }

    @Override
    @Idempotent
    @RateLimiter(name = "delete")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN') and @access.redirectRule(#id)")
    public ResponseEntity<ResponseHttp<?>> delete(
            Long id,
            String idempotencyKey
    ) {
        Result<Void> result = deleteUrlRedirectRule.execute(id);
        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                null,
                                "Rule deleted",
                                idempotencyKey
                        )
                );
    }

    @Override
    @Idempotent
    @RateLimiter(name = "create")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN') and @access.url(#dto.urlId())")
    public ResponseEntity<ResponseHttp<UrlRedirectRuleDTO>> create(
            CreateUrlRedirectRuleDTO dto,
            String idempotencyKey
    ) {
        Result<UrlRedirectRuleModel> result = createUrlRedirectRule.execute(dto);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toDTO(result.getValue()),
                                "Rule created",
                                idempotencyKey
                        )
                );
    }
}
