package com.read.api.domain.redirect;

import java.util.Optional;

/** Porta: guarda os dados do redirecionamento. As regras são avaliadas sempre, mesmo com o dado em cache. */
public interface RedirectCache {

    Optional<RedirectSnapshot> find(String shortCode);

    void save(RedirectSnapshot snapshot);

    void evict(String shortCode);
}
