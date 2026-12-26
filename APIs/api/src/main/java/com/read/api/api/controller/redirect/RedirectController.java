package com.read.api.api.controller.redirect;

import com.read.api.api.controller.base.RestApiController;
import com.read.api.api.dto.ResponseHTTP;
import com.read.api.application.usecase.interfaces.url.ResolveShortCodeUseCase;
import com.read.api.domain.redirect.UserAgentParser;
import com.read.api.domain.redirect.Visitor;
import com.read.api.domain.security.CurrentUserProvider;
import com.read.api.domain.security.Role;
import com.read.api.utils.annotation.ratelimit.RateLimited;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;

import java.net.URI;

@RestApiController
@RequiredArgsConstructor
public class RedirectController implements RedirectControllerDocs {

    private final ResolveShortCodeUseCase resolve;
    private final CurrentUserProvider currentUser;

    @Override
    @RateLimited("redirect")
    public ResponseEntity<ResponseHTTP<Void>> open(String shortCode, String userAgent, String password, HttpServletRequest request) {
        // País e região dependem de uma base de geolocalização, que ainda não existe.
        // O IP vem da conexão; atrás de proxy, server.forward-headers-strategy cuida do X-Forwarded-For.
        Visitor visitor = new Visitor(request.getRemoteAddr(), userAgent, null, null, null,
                UserAgentParser.os(userAgent), UserAgentParser.browser(userAgent),
                currentUser.id(), currentUser.hasAnyRole(Role.ADMIN, Role.SUPER_ADMIN), password);

        Result<String> result = resolve.execute(shortCode, visitor);

        // Guardar a resposta no navegador faria as visitas seguintes pularem as regras.
        var response = ResponseEntity.status(result.getStatusCode()).cacheControl(CacheControl.noStore());
        return result.isFailure()
                ? response.body(ResponseHTTP.error(result.getMessage()))
                : response.location(URI.create(result.getValue())).build();
    }
}
