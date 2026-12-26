package com.write.api.infra.security;

import com.write.api.infrastructure.config.WorkerIdResolver;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class WorkerIdResolverTest {

    @Test
    void shouldPreferConfiguredId() {
        assertThat(WorkerIdResolver.resolve(7, "write-api-3")).isEqualTo(7);
    }

    @Test
    void shouldUseStatefulSetOrdinal() {
        assertThat(WorkerIdResolver.resolve(-1, "write-api-3")).isEqualTo(3);
    }

    @Test
    void shouldStayInRangeForAnyHost() {
        assertThat(WorkerIdResolver.resolve(-1, "a1b2c3d4e5f6")).isBetween(0L, 31L);
        assertThat(WorkerIdResolver.resolve(-1, null)).isBetween(0L, 31L);
    }

    @Test
    void shouldRefuseOrdinalThatWouldCollide() {
        assertThatThrownBy(() -> WorkerIdResolver.resolve(-1, "write-api-32")).isInstanceOf(IllegalStateException.class);
    }
}
