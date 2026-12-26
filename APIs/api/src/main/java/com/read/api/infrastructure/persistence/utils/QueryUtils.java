package com.read.api.infrastructure.persistence.utils;

import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import java.util.Arrays;
import java.util.Collection;
import java.util.regex.Pattern;

/** Critérios opcionais: valor ausente não filtra. Entrada inválida vira {@link IllegalArgumentException} (400). */
public final class QueryUtils {

    private static final int MAX_TEXT = 200;

    private QueryUtils() {}

    /** Contém o texto, sem diferenciar maiúsculas. O texto é literal, nunca expressão regular. */
    public static void addLike(Query query, String field, String value) {
        if (isBlank(value)) return;
        query.addCriteria(contains(field, value));
    }

    /** Contém o texto em pelo menos um dos campos. */
    public static void addSearch(Query query, String value, String... fields) {
        if (isBlank(value)) return;
        query.addCriteria(new Criteria().andOperator(new Criteria()
                .orOperator(Arrays.stream(fields).map(field -> contains(field, value)).toList())));
    }

    public static void addEquals(Query query, String field, Object value) {
        if (value != null) query.addCriteria(Criteria.where(field).is(value));
    }

    public static void addIn(Query query, String field, Collection<?> values) {
        if (values != null && !values.isEmpty()) query.addCriteria(Criteria.where(field).in(values));
    }

    public static <T extends Comparable<? super T>> void addRange(Query query, String field, T from, T to) {
        if (from == null && to == null) return;
        if (from != null && to != null && from.compareTo(to) > 0) {
            throw new IllegalArgumentException("Invalid range for " + field + ": start is after end");
        }

        Criteria criteria = Criteria.where(field);
        if (from != null) criteria.gte(from);
        if (to != null) criteria.lte(to);
        query.addCriteria(criteria);
    }

    private static Criteria contains(String field, String value) {
        String text = value.trim();
        if (text.length() > MAX_TEXT) throw new IllegalArgumentException("Filter " + field + " is too long");
        return Criteria.where(field).regex(Pattern.quote(text), "i");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
