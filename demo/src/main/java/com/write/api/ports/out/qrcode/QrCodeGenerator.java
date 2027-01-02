package com.write.api.ports.out.qrcode;

import com.write.api.application.dto.url.GenerateUrlQrCodeDTO;

public interface QrCodeGenerator {
    byte[] generate(String content, GenerateUrlQrCodeDTO dto);
}
