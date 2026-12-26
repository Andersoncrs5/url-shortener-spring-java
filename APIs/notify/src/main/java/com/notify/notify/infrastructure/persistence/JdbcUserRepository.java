package com.notify.notify.infrastructure.persistence;

import com.notify.notify.domain.model.User;
import com.notify.notify.domain.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserRepository extends JdbcReplica<User> implements UserRepository {

    JdbcUserRepository(JdbcTemplate jdbc) {
        super(jdbc, "users", "name", "email", "active", "email_verified", "blocked_at");
    }

    @Override
    public Optional<User> findById(Long id) {
        Set<String> roles = new HashSet<>(jdbc.queryForList(
                "SELECT r.name FROM user_roles l JOIN roles r ON r.id = l.role_id WHERE l.user_id = ?", String.class, id));

        return jdbc.query("SELECT * FROM users WHERE id = ?", (row, i) -> new User(
                row.getLong("id"), row.getString("name"), row.getString("email"), row.getBoolean("active"),
                row.getBoolean("email_verified"), row.getObject("blocked_at", LocalDateTime.class), roles), id).stream().findFirst();
    }

    @Override
    protected Long id(User user) {
        return user.id();
    }

    @Override
    protected Object[] values(User user) {
        return new Object[]{user.name(), user.email(), user.active(), user.emailVerified(), user.blockedAt()};
    }
}
