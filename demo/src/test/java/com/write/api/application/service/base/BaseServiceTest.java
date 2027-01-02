package com.write.api.application.service.base;

import static org.mockito.Mockito.lenient;
import static org.mockito.ArgumentMatchers.any;
import org.junit.jupiter.api.BeforeEach;
import com.write.api.application.shared.Result;
import com.write.api.ports.in.permission.CheckOwnerPermissionUseCase;
import com.write.api.ports.in.permission.CheckUrlPermissionUseCase;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.write.api.core.domain.service.SnowflakeIdGenerator;
import com.write.api.infrastructure.config.cache.RedisCrudService;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public abstract class BaseServiceTest {

    @Mock protected RedisCrudService redisCrudService;

    @Mock protected SnowflakeIdGenerator idGen;

    @Mock protected ObjectMapper objectMapper;

    @Mock protected CheckUrlPermissionUseCase urlPermission;

    @Mock protected CheckOwnerPermissionUseCase ownerPermission;

    @BeforeEach
    void allowByDefault() {
        lenient().when(urlPermission.execute(any(), any())).thenReturn(Result.success());
        lenient().when(ownerPermission.execute(any(), any())).thenReturn(Result.success());
    }

}