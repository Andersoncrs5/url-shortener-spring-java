package com.notify.notify.domain.repository;

import com.notify.notify.domain.model.User;
import java.util.Optional;

public interface UserRepository extends ReplicaRepository<User> {

    /** Os papéis vêm dos vínculos, em qualquer ordem que usuário, papel e vínculo tenham chegado. */
    Optional<User> findById(Long id);
}
