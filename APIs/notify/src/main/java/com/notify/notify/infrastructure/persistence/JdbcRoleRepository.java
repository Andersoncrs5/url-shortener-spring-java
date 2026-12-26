package com.notify.notify.infrastructure.persistence;

import com.notify.notify.domain.model.Role;
import com.notify.notify.domain.repository.RoleRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRoleRepository extends JdbcReplica<Role> implements RoleRepository {

    JdbcRoleRepository(JdbcTemplate jdbc) {
        super(jdbc, "roles", "name", "description", "active");
    }

    @Override
    protected Long id(Role role) {
        return role.id();
    }

    @Override
    protected Object[] values(Role role) {
        return new Object[]{role.name(), role.description(), role.active()};
    }
}
