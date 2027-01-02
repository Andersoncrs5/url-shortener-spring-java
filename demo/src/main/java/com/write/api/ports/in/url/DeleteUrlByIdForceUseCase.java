package com.write.api.ports.in.url;

import com.write.api.application.shared.Result;
import com.write.api.shared.validation.snowflake.IsId;

public interface DeleteUrlByIdForceUseCase {
    /**
     * Used by the system, without an user.
     */
    Result<Void> execute(@IsId Long id);

    Result<Void> execute(@IsId Long id, @IsId Long userId);
}
