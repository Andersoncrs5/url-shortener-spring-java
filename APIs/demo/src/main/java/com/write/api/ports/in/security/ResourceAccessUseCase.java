package com.write.api.ports.in.security;

/**
 * Decide se o usuário autenticado pode alterar um recurso: dono ou administrador.
 * Recurso inexistente é liberado aqui, para o caso de uso responder 404.
 */
public interface ResourceAccessUseCase {
    boolean url(Long urlId);
    boolean tag(Long tagId);
    boolean tagLink(Long linkId);
    boolean accessRule(Long ruleId);
    boolean redirectRule(Long ruleId);
}
