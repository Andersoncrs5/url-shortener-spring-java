package com.write.api.infra.security;

import com.write.api.adapters.in.web.shared.annotations.RestApiController;
import com.write.api.infrastructure.config.api.idempotent.Idempotent;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.lang.reflect.Method;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Trava de arquitetura: endpoint novo sem regra de acesso declarada quebra o build.
 * Também garante que as anotações fiquem na classe, porque os aspectos não enxergam as da interface.
 */
class EndpointRulesTest {

    private static final Set<String> PUBLIC = Set.of(
            "AuthController.login", "AuthController.register", "AuthController.refreshToken",
            "UrlController.createInternal");

    private List<Method> endpoints() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestApiController.class));
        List<Method> methods = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents("com.write.api")) {
            for (Method method : Class.forName(bean.getBeanClassName()).getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) methods.add(method);
            }
        }
        return methods;
    }

    private String name(Method method) {
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }

    @Test
    void everyEndpointShouldDeclareAccessRule() throws Exception {
        assertThat(endpoints()).hasSizeGreaterThan(20);
        assertThat(endpoints().stream()
                .filter(m -> !PUBLIC.contains(name(m)))
                .filter(m -> !AnnotatedElementUtils.isAnnotated(m, PreAuthorize.class))
                .map(this::name)).isEmpty();
    }

    @Test
    void everyEndpointShouldBeRateLimitedOnTheClass() throws Exception {
        assertThat(endpoints().stream().filter(m -> !m.isAnnotationPresent(RateLimiter.class)).map(this::name)).isEmpty();
    }

    @Test
    void everyWriteWithIdentityShouldBeIdempotentOnTheClass() throws Exception {
        assertThat(endpoints().stream()
                .filter(m -> !name(m).startsWith("AuthController"))
                .filter(m -> !List.of(AnnotatedElementUtils.findMergedAnnotation(m, RequestMapping.class).method())
                        .contains(RequestMethod.GET))
                .filter(m -> !m.isAnnotationPresent(Idempotent.class))
                .map(this::name)).isEmpty();
    }
}
