package com.write.api.adapters.in.web.shared.annotations.security;

import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.*;

/** Só administradores. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public @interface RequireAdmin {
}
