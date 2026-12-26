package com.read.api.application.replication;

import java.util.Optional;

/** Porta: entende o formato em que o banco de escrita publica as mudanças. */
public interface ChangeEventReader {

    /** @return vazio quando a mensagem é mudança de estrutura (CREATE, ALTER), que não traz linhas */
    Optional<ChangeEvent> read(String payload);
}
