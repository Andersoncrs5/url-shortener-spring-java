package com.read.api.infrastructure.config.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.read.api.infrastructure.properties.JwtProperties;
import com.read.api.utils.metrics.observed.ObservedMetric;
import com.read.api.utils.result.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.util.Date;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private static final String ACCESS = "access";

    private final JwtProperties properties;

    /** Id do dono de um token de acesso válido. Quem emite o token é o serviço de escrita. */
    @ObservedMetric("token.validate.token")
    public Result<Long> validateAccessToken(String token) {
        try {
            SignedJWT jwt = SignedJWT.parse(token);
            if (!jwt.verify(new MACVerifier(properties.getJwt().getSecret().getBytes()))) {
                return Result.failure(401, "Assinatura do token inválida.");
            }

            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (claims.getExpirationTime() == null || claims.getExpirationTime().before(new Date())) {
                return Result.failure(401, "Token expirado.");
            }
            if (!ACCESS.equals(claims.getStringClaim("type")) || claims.getLongClaim("userId") == null) {
                return Result.failure(401, "Token inválido.");
            }
            return Result.success(claims.getLongClaim("userId"));
        } catch (ParseException | JOSEException e) {
            log.debug("Token rejected: {}", e.getMessage());
            return Result.failure(401, "Token inválido.");
        }
    }
}
