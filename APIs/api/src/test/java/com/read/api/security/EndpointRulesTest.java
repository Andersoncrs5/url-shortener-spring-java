package com.read.api.security;

import com.read.api.api.controller.base.RestApiController;
import com.read.api.utils.annotation.ratelimit.RateLimited;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Endpoint novo sem regra de acesso ou limite declarado na classe quebra o build. */
class EndpointRulesTest {

    @Test
    void everyEndpointShouldDeclareAccessRuleAndRateLimit() throws Exception {
        List<Method> endpoints = endpoints();
        assertThat(endpoints).hasSizeGreaterThan(15);
        assertThat(endpoints).allSatisfy(method -> {
            assertThat(method.isAnnotationPresent(RateLimited.class)).as("rate limit of %s", method).isTrue();
            boolean isPublic = method.getDeclaringClass().getSimpleName().equals("RedirectController");
            assertThat(AnnotatedElementUtils.isAnnotated(method, PreAuthorize.class)).as("access rule of %s", method).isEqualTo(!isPublic);
        });
    }

    private static List<Method> endpoints() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestApiController.class));
        List<Method> methods = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents("com.read.api")) {
            for (Method method : Class.forName(bean.getBeanClassName()).getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) methods.add(method);
            }
        }
        return methods;
    }
}
