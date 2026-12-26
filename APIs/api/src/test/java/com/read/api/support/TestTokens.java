package com.read.api.support;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.read.api.domain.model.UserModel;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Emite o mesmo token do serviço de escrita. */
public final class TestTokens {

    private static final String SECRET = "test-only-secret-test-only-secret-test-only-secret-test-only-secret";

    private TestTokens() {}

    public static String access(UserModel user) {
        return token(user, "access", Duration.ofHours(1), SECRET);
    }

    public static String token(UserModel user, String type, Duration validity, String secret) {
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
                    .subject(user.getEmail())
                    .claim("userId", user.getId())
                    .claim("type", type)
                    .expirationTime(Date.from(Instant.now().plus(validity)))
                    .build());
            jwt.sign(new MACSigner(secret.getBytes()));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
