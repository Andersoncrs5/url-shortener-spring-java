package com.notify.notify.infrastructure.persistence;

import com.notify.notify.domain.model.UserRole;
import com.notify.notify.domain.repository.UserRoleRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserRoleRepository extends JdbcReplica<UserRole> implements UserRoleRepository {

    JdbcUserRoleRepository(JdbcTemplate jdbc) {
        super(jdbc, "user_roles", "user_id", "role_id");
    }

    @Override
    protected Long id(UserRole link) {
        return link.id();
    }

    @Override
    protected Object[] values(UserRole link) {
        return new Object[]{link.userId(), link.roleId()};
    }
}
