package com.write.api.bootstrap;

import com.write.api.ports.in.userRole.AssignDefaultRoleUseCase;
import com.write.api.ports.out.repository.IUserRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/** Contas criadas antes do RBAC não têm papel e ficariam sem acesso: recebem USER. */
@Slf4j
@Order(4)
@Component
@RequiredArgsConstructor
public class DefaultRoleBootstrap implements ApplicationRunner {

    private static final int BATCH = 500;

    private final IUserRoleRepository userRoles;
    private final AssignDefaultRoleUseCase assignDefaultRole;

    @Override
    public void run(ApplicationArguments args) {
        List<Long> pending;
        do {
            pending = userRoles.findUserIdsWithoutRole(BATCH);
            for (Long userId : pending) {
                if (assignDefaultRole.execute(userId).isFailure()) {
                    log.error("Default role not assigned: stopping backfill");
                    return;
                }
            }
        } while (pending.size() == BATCH);
    }
}
