package com.read.api.application.usecase.interfaces.url;

import com.read.api.domain.redirect.Visitor;
import com.read.api.utils.result.Result;

public interface ResolveShortCodeUseCase {

    /** Endereço de destino para o visitante, ou o motivo da recusa. */
    Result<String> execute(String shortCode, Visitor visitor);
}
