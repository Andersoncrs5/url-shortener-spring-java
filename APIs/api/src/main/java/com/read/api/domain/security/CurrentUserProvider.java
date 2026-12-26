package com.read.api.domain.security;

/** Porta: quem está autenticado na requisição. */
public interface CurrentUserProvider {

    Long id();

    boolean hasAnyRole(Role... roles);
}
