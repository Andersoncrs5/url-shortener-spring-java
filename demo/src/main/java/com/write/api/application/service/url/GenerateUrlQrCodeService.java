package com.write.api.application.service.url;

import com.write.api.application.dto.url.GenerateUrlQrCodeDTO;
import com.write.api.application.dto.url.UrlQrCodeDTO;
import com.write.api.application.shared.Result;
import com.write.api.application.shared.annotations.TrackExecutionTime;
import com.write.api.core.domain.enums.QrCodeFormatEnum;
import com.write.api.core.domain.model.UrlModel;
import com.write.api.infrastructure.config.properties.ShortUrlProperties;
import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.write.api.ports.in.url.GenerateUrlQrCodeUseCase;
import com.write.api.ports.out.qrcode.QrCodeGenerator;
import com.write.api.ports.out.repository.IUrlRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class GenerateUrlQrCodeService implements GenerateUrlQrCodeUseCase {

    IUrlRepository repository;
    CheckUrlPermissionUseCase urlPermission;
    QrCodeGenerator qrCodeGenerator;
    ShortUrlProperties properties;

    @Override
    @TrackExecutionTime("url.qrcode.generate")
    public Result<UrlQrCodeDTO> execute(Long id, GenerateUrlQrCodeDTO dto, Long userId) {
        if (dto.format() == QrCodeFormatEnum.WEBP) {
            return Result.failure(400, "WEBP is not supported. Use PNG, JPG or SVG");
        }

        if (dto.foregroundColor().equalsIgnoreCase(dto.backgroundColor())) {
            return Result.failure(400, "Foreground and background colors must be different");
        }

        UrlModel url = repository.findById(id).orElse(null);

        if (url == null) {
            return Result.failure(404, "Url not found");
        }

        Result<Void> permission = urlPermission.execute(id, userId);
        if (permission.isFailure()) return Result.failure(permission.getErrors(), permission.getStatusCode());

        String shortUrl = properties.getBaseUrl().replaceAll("/+$", "") + "/" + url.getShortCode();

        return Result.success(
                new UrlQrCodeDTO(
                        qrCodeGenerator.generate(shortUrl, dto),
                        contentType(dto.format()),
                        url.getShortCode() + "." + dto.format().name().toLowerCase()
                ),
                200
        );
    }

    private String contentType(QrCodeFormatEnum format) {
        return switch (format) {
            case PNG -> "image/png";
            case JPG -> "image/jpeg";
            case SVG -> "image/svg+xml";
            case WEBP -> "image/webp";
        };
    }
}
