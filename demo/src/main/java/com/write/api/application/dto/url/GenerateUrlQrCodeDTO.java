package com.write.api.application.dto.url;

import com.write.api.core.domain.enums.QrCodeFormatEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

public record GenerateUrlQrCodeDTO(

        @Min(value = 100, message = "Size must be at least 100")
        @Max(value = 2000, message = "Size must not exceed 2000")
        @Schema(description = "Width and height in pixels", example = "300", defaultValue = "300")
        Integer size,

        @Schema(description = "PNG, JPG or SVG", example = "PNG", defaultValue = "PNG")
        QrCodeFormatEnum format,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Foreground color must be in the format #RRGGBB")
        @Schema(example = "#000000", defaultValue = "#000000")
        String foregroundColor,

        @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Background color must be in the format #RRGGBB")
        @Schema(example = "#FFFFFF", defaultValue = "#FFFFFF")
        String backgroundColor

) {
    public GenerateUrlQrCodeDTO {
        if (size == null) size = 300;
        if (format == null) format = QrCodeFormatEnum.PNG;
        if (foregroundColor == null) foregroundColor = "#000000";
        if (backgroundColor == null) backgroundColor = "#FFFFFF";
    }
}
