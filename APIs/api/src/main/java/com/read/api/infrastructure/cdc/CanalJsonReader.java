package com.read.api.infrastructure.cdc;

import java.util.Optional;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.read.api.application.replication.ChangeEvent;
import com.read.api.application.replication.ChangeEventReader;
import com.read.api.application.replication.ChangeType;
import com.read.api.application.replication.ReplicationException;
import com.read.api.domain.model.base.BaseModel;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.module.SimpleModule;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;

/**
 * Lê o canal-json do TiCDC: colunas em snake_case, valores em texto, booleano como 0/1, data com espaço no lugar do
 * T e coluna ENUM pela posição, contada a partir de 1.
 */
@Component
public class CanalJsonReader implements ChangeEventReader {

    private static final DateTimeFormatter SQL_DATE_TIME = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
            .toFormatter();

    private final ObjectMapper mapper = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .serializationInclusion(JsonInclude.Include.ALWAYS)
            .addModule(sqlTypes())
            .build();

    @Override
    public Optional<ChangeEvent> read(String payload) {
        try {
            JsonNode root = mapper.readTree(payload);
            if (root.path("isDdl").asBoolean()) return Optional.empty();

            JsonNode rows = root.path("data").isArray() ? root.path("data") : root.path("old");
            if (!rows.isArray() || rows.isEmpty()) throw new ReplicationException("Change event without rows");

            long committedAt = root.path("es").asLong();
            List<ChangeEvent.Row> values = new ArrayList<>();
            rows.forEach(row -> values.add(new JsonRow(row, committedAt)));

            return Optional.of(new ChangeEvent(root.path("table").asText(), ChangeType.valueOf(root.path("type").asText()), committedAt, values));
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new ReplicationException("Unreadable change event: " + e.getMessage(), e);
        }
    }

    private class JsonRow implements ChangeEvent.Row {

        private final JsonNode row;
        private final long committedAt;

        JsonRow(JsonNode row, long committedAt) {
            this.row = row;
            this.committedAt = committedAt;
        }

        @Override
        public <T> T as(Class<T> type) {
            try {
                T value = mapper.treeToValue(row, type);
                if (value instanceof BaseModel model) model.setCommittedAt(committedAt);
                return value;
            } catch (JsonProcessingException e) {
                throw new ReplicationException("Unreadable row: " + e.getOriginalMessage(), e);
            }
        }
    }

    private static SimpleModule sqlTypes() {
        SimpleModule module = new SimpleModule();
        module.addDeserializer(Boolean.class, new SqlBoolean());
        module.addDeserializer(boolean.class, new SqlBoolean());
        module.addDeserializer(LocalDateTime.class, new SqlDateTime());
        module.setDeserializerModifier(new BeanDeserializerModifier() {
            @Override
            public JsonDeserializer<?> modifyEnumDeserializer(
                    DeserializationConfig config, JavaType type, BeanDescription description, JsonDeserializer<?> original
            ) {
                return new SqlEnum(type.getRawClass());
            }
        });
        return module;
    }

    private static class SqlBoolean extends JsonDeserializer<Boolean> {
        @Override
        public Boolean deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String value = parser.getValueAsString();
            return "1".equals(value) || "true".equalsIgnoreCase(value);
        }

        @Override
        public Boolean getNullValue(DeserializationContext context) {
            return false;
        }
    }

    private static class SqlDateTime extends JsonDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String value = parser.getValueAsString();
            return value == null || value.isBlank() ? null : LocalDateTime.parse(value.replace('T', ' '), SQL_DATE_TIME);
        }
    }

    private static class SqlEnum extends JsonDeserializer<Object> {

        private final Object[] constants;

        SqlEnum(Class<?> type) {
            this.constants = type.getEnumConstants();
        }

        @Override
        public Object deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            String value = parser.getValueAsString();
            if (value == null || value.isBlank()) return null;

            boolean position = value.chars().allMatch(Character::isDigit);
            for (int i = 0; i < constants.length; i++) {
                if (position ? i + 1 == Integer.parseInt(value) : ((Enum<?>) constants[i]).name().equals(value)) return constants[i];
            }
            throw context.weirdStringException(value, constants.getClass().getComponentType(), "unknown value");
        }
    }
}
