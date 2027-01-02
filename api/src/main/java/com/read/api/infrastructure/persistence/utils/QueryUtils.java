package com.read.api.infrastructure.persistence.utils;

import java.util.List;
import java.util.Collection;
import java.util.regex.Pattern;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

public final class QueryUtils {

    private QueryUtils() {}

    public static void addLike(
            Query query,
            String field,
            String value
    ) {

        if (value != null &&
                !value.isBlank()) {

            query.addCriteria(
                    Criteria.where(field)
                            .regex(Pattern.quote(value), "i")
            );
        }
    }

    public static void addEquals(
            Query query,
            String field,
            Object value
    ) {

        if (value != null) {

            query.addCriteria(
                    Criteria.where(field)
                            .is(value)
            );
        }
    }

    /**
     * @param allowed values that can be read, null means no restriction
     */
    public static void addOwned(
            Query query,
            String field,
            Object value,
            Collection<?> allowed
    ) {
        if (allowed == null) {
            addEquals(query, field, value);

            return;
        }

        if (value == null) {
            query.addCriteria(Criteria.where(field).in(allowed));

            return;
        }

        query.addCriteria(
                Criteria.where(field)
                        .in(allowed.contains(value) ? List.of(value) : List.of())
        );
    }

    public static void addRange(
            Query query,
            String field,
            Object from,
            Object to
    ) {

        if (from == null && to == null) {
            return;
        }

        Criteria criteria =
                Criteria.where(field);

        if (from != null) {
            criteria.gte(from);
        }

        if (to != null) {
            criteria.lte(to);
        }

        query.addCriteria(criteria);
    }
}