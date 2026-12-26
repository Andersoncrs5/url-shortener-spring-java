package com.read.api.api.controller.url;

import com.read.api.application.security.ResourceAccess;
import org.springframework.security.access.prepost.PreAuthorize;
import com.read.api.api.controller.base.RestApiController;
import com.read.api.api.dto.ResponseHTTP;
import com.read.api.api.dto.url.UrlDTO;
import com.read.api.api.dto.url.UrlFilter;
import com.read.api.application.usecase.interfaces.url.FindAllUrlUseCase;
import com.read.api.application.usecase.interfaces.url.FindUrlByIdUseCase;
import com.read.api.domain.model.UrlModel;
import com.read.api.utils.annotation.ratelimit.RateLimited;
import com.read.api.utils.result.Result;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;


@RestApiController("v1/url")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlController implements UrlControllerDocs {

    UrlMapperController mapper;
    FindAllUrlUseCase findAll;
    ResourceAccess access;
    FindUrlByIdUseCase findById;

    @Override
    @PreAuthorize("@access.url(#id)")
    @RateLimited("read-strong")
    public ResponseEntity<ResponseHTTP<UrlDTO>> findById(Long id) {
        Result<UrlModel> result = findById.execute(id);

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHTTP.error(result.getMessage()));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHTTP.success(
                                mapper.toDTO(result.getValue()),
                                "Url found"
                        )
                );
    }

    @Override
    @PreAuthorize("isAuthenticated()")
    @RateLimited("read-low")
    public ResponseEntity<Page<UrlDTO>> findAllFilter(
            UrlFilter filter,
            UrlPageRequestDTO page
    ) {
        Long owner = access.ownerScope();
        if (owner != null) filter.setUserId(owner);
        Page<UrlModel> result = findAll.execute(filter, page.toPageable());

        var items = result.map(mapper::toDTO);

        return ResponseEntity.ok(items);
    }

}
