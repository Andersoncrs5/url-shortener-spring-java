package com.read.api.domain.redirect;

/** Porta: conta as visitas de um IP a uma URL no minuto corrente, já incluindo esta. */
@FunctionalInterface
public interface VisitCounter {

    long hit(Long urlId, String ip);
}
