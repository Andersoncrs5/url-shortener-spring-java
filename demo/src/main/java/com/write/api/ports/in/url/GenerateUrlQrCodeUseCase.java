package com.write.api.ports.in.url;

import com.write.api.application.dto.url.GenerateUrlQrCodeDTO;
import com.write.api.application.dto.url.UrlQrCodeDTO;
import com.write.api.application.shared.Result;
import com.write.api.shared.validation.snowflake.IsId;

public interface GenerateUrlQrCodeUseCase {
    Result<UrlQrCodeDTO> execute(@IsId Long id, GenerateUrlQrCodeDTO dto, @IsId Long userId);
}
