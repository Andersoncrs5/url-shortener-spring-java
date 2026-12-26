package com.write.api.adapters.in.web.shared.annotations.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.*;

/** Quem pode criar conteúdo. VIEWER fica de fora: só lê. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN')")
public @interface RequireMember {
}
