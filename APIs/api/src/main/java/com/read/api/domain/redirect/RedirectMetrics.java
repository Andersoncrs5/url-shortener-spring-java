package com.read.api.domain.redirect;

/** Porta: números de negócio do redirecionamento. */
public interface RedirectMetrics {

    void redirected(Visitor visitor);

    void blocked(AccessDenial denial);

    void notFound();
}
