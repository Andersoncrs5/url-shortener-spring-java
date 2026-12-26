package com.notify.notify.infrastructure.messaging;

import com.notify.notify.application.replication.Change;
import com.notify.notify.application.replication.ReplicateChangeUseCase;
import com.notify.notify.domain.model.Role;
import com.notify.notify.domain.model.User;
import com.notify.notify.domain.model.UserRole;
import com.notify.notify.domain.repository.ReplicaRepository;
import com.notify.notify.domain.repository.RoleRepository;
import com.notify.notify.domain.repository.UserRepository;
import com.notify.notify.domain.repository.UserRoleRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Mantém as cópias de usuários e papéis a partir do canal-json do TiCDC. */
@Component
@RequiredArgsConstructor
class ChangeConsumer {

    private final JsonMapper mapper;
    private final ReplicateChangeUseCase replicate;
    private final UserRepository users;
    private final RoleRepository roles;
    private final UserRoleRepository userRoles;
    private final MeterRegistry registry;

    @KafkaListener(id = "cdc", idIsGroup = false, topics = {"users", "roles", "user_roles"})
    public void consume(ConsumerRecord<String, String> message) {
        CanalJson event = CanalJson.read(mapper, message.value());
        switch (event.table()) {
            case "users" -> apply(event, users, row -> new User(row.id(), row.text("name"), row.text("email"),
                    row.bool("active"), row.bool("email_verified"), row.dateTime("blocked_at"), Set.of()));
            case "roles" -> apply(event, roles, row -> new Role(row.id(), row.text("name"), row.text("description"), row.bool("active")));
            case "user_roles" -> apply(event, userRoles, row -> new UserRole(row.id(), row.number("user_id"), row.number("role_id")));
            default -> throw new IllegalArgumentException("No replica for table " + event.table());
        }
        registry.timer("cdc.lag", "table", event.table())
                .record(Duration.ofMillis(Math.max(0, System.currentTimeMillis() - event.committedAt())));
    }

    private <T> void apply(CanalJson event, ReplicaRepository<T> replica, Function<CanalJson.Row, T> read) {
        event.rows().forEach(row -> replicate.execute(
                new Change<>(event.deletion() ? null : read.apply(row), row.id(), event.deletion(), event.committedAt()), replica));
    }
}
