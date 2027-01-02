package com.write.api.adapters.in.web.controller.provider;

import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import com.write.api.ports.in.url.GenerateUrlQrCodeUseCase;
import com.write.api.application.dto.url.UrlQrCodeDTO;
import com.write.api.application.dto.url.GenerateUrlQrCodeDTO;
import com.write.api.adapters.in.web.controller.docs.UrlControllerDocs;
import com.write.api.adapters.in.web.mapper.UrlMapper;
import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.adapters.in.web.shared.response.ResponseHttp;
import com.write.api.application.dto.url.CreateUrlDTO;
import com.write.api.application.dto.url.UpdateUrlDTO;
import com.write.api.application.dto.url.UrlResponseDTO;
import com.write.api.application.shared.Result;
import com.write.api.core.domain.model.UrlModel;
import com.write.api.infrastructure.config.security.classes.UserPrincipal;
import com.write.api.ports.in.url.*;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.jspecify.annotations.NonNull;
import org.springframework.http.ResponseEntity;

@RequiredArgsConstructor
@RestApiController("v1/url")
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class UrlController implements UrlControllerDocs {

    UrlMapper mapper;
    CreateUrlUseCase createUrl;
    DeleteUrlByIdSoftUseCase deleteUrlByIdSoft;
    DeleteUrlByIdForceUseCase deleteUrlByIdForce;
    UpdateUrlUseCase updateUrl;
    CreateUrlFromApiKeyUseCase createUrlFromApiKey;
    GenerateUrlQrCodeUseCase generateUrlQrCode;

    @Override
    public ResponseEntity<ResponseHttp<UrlResponseDTO>> createInternal(
            CreateUrlDTO dto,
            String idempotencyKey,
            String key
    ) {
        Result<UrlModel> result = createUrlFromApiKey.execute(key, dto);

        return responseCreateUrl(idempotencyKey, result);
    }

    @Override
    public ResponseEntity<ResponseHttp<UrlResponseDTO>> create(
            CreateUrlDTO dto,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<UrlModel> result = createUrl.execute(dto, principal.getId());

        return responseCreateUrl(idempotencyKey, result);
    }

    private @NonNull ResponseEntity<ResponseHttp<UrlResponseDTO>> responseCreateUrl(String idempotencyKey, Result<UrlModel> result) {
        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toResponse(result.getValue()),
                                "Url created",
                                idempotencyKey
                        )
                );
    }

    @Override
    public ResponseEntity<ResponseHttp<?>> delete(
            Long id,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<Void> result = deleteUrlByIdSoft.execute(id, principal.getId());
        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toResponse(null),
                                "Url deleted",
                                idempotencyKey
                        )
                );
    }

    @Override
    public ResponseEntity<ResponseHttp<?>> deleteForce(
            Long id,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<Void> result = deleteUrlByIdForce.execute(id, principal.getId());
        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                null,
                                "Url deleted forced",
                                idempotencyKey
                        )
                );
    }

    @Override
    public ResponseEntity<ResponseHttp<?>> update(
            Long id,
            UpdateUrlDTO dto,
            String idempotencyKey,
            UserPrincipal principal
    ) {
        Result<UrlModel> result = updateUrl.execute(id, dto, principal.getId());
        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage(), idempotencyKey));
        }

        return ResponseEntity.status(result.getStatusCode())
                .body(
                        ResponseHttp.success(
                                mapper.toResponse(result.getValue()),
                                "Url updated",
                                idempotencyKey
                        )
                );
    }

    @Override
    public ResponseEntity<?> qrCode(
            Long id,
            GenerateUrlQrCodeDTO dto,
            UserPrincipal principal
    ) {
        Result<UrlQrCodeDTO> result = generateUrlQrCode.execute(id, dto, principal.getId());

        if (result.isFailure()) {
            return ResponseEntity
                    .status(result.getStatusCode())
                    .body(ResponseHttp.error(result.getMessage()));
        }

        UrlQrCodeDTO qrCode = result.getValue();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(qrCode.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + qrCode.fileName() + "\"")
                .body(qrCode.content());
    }

}
