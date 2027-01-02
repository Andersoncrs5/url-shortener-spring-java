package com.write.api.application.dto.url;

public record UrlQrCodeDTO(
        byte[] content,
        String contentType,
        String fileName
) {
}
