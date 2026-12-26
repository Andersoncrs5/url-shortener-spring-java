package com.write.api.infrastructure.config;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cada réplica precisa de um worker id próprio, senão duas geram o mesmo Snowflake.
 * Ordem: valor configurado, número do pod no StatefulSet, hash do hostname.
 */
public final class WorkerIdResolver {

    private static final int WORKERS = 32;
    private static final Pattern ORDINAL = Pattern.compile("-(\\d{1,4})$");

    private WorkerIdResolver() {}

    public static long resolve(long configured, String hostname) {
        if (configured >= 0) return configured;
        if (hostname == null) return 0;

        Matcher matcher = ORDINAL.matcher(hostname);
        if (!matcher.find()) return Math.floorMod(hostname.hashCode(), WORKERS);

        long ordinal = Long.parseLong(matcher.group(1));
        if (ordinal >= WORKERS) {
            throw new IllegalStateException("At most " + WORKERS + " replicas can generate ids; got " + hostname);
        }
        return ordinal;
    }
}
