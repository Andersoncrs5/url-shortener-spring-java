package com.notify.notify.infrastructure.messaging;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Evento canal-json do TiCDC: colunas em snake_case, valores em texto, booleano como 0/1 e data com espaço no lugar do T.
 * Mudança de estrutura (CREATE, ALTER) vem sem linhas. A linha removida vem em {@code data}, como nas outras mudanças.
 */
record CanalJson(String table, boolean deletion, long committedAt, List<Row> rows) {

    static CanalJson read(JsonMapper mapper, String payload) {
        JsonNode root = mapper.readTree(payload);
        List<Row> rows = new ArrayList<>();
        for (JsonNode row : root.path("data")) rows.add(new Row(row));
        boolean schemaChange = root.path("isDdl").asBoolean();
        if (rows.isEmpty() && !schemaChange) throw new IllegalArgumentException("Change event without rows");
        return new CanalJson(root.path("table").asString(), "DELETE".equals(root.path("type").asString()), root.path("es").asLong(), rows);
    }

    record Row(JsonNode columns) {

        Long id() {
            Long id = number("id");
            if (id == null) throw new IllegalArgumentException("Change event without id");
            return id;
        }

        String text(String column) {
            JsonNode value = columns.path(column);
            return value.isNull() || value.isMissingNode() ? null : value.asString();
        }

        Long number(String column) {
            String value = text(column);
            return value == null ? null : Long.valueOf(value);
        }

        boolean bool(String column) {
            String value = text(column);
            return "1".equals(value) || "true".equalsIgnoreCase(value);
        }

        LocalDateTime dateTime(String column) {
            String value = text(column);
            return value == null || value.isBlank() ? null : LocalDateTime.parse(value.replace(' ', 'T'));
        }
    }
}
