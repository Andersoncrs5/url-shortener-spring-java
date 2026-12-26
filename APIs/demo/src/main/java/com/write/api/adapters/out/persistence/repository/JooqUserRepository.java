package com.write.api.adapters.out.persistence.repository;

import com.write.api.core.domain.exception.ConcurrentUpdateException;
import com.write.api.adapters.out.persistence.base.JooqRepository;
import com.write.api.adapters.out.persistence.mapper.UserRepositoryMapper;
import com.write.api.application.shared.annotations.UseRepository;
import com.write.api.core.domain.model.UserModel;
import com.write.api.generated.jooq.tables.records.UsersRecord;
import com.write.api.ports.out.repository.IUserRepository;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;

import java.time.LocalDateTime;
import java.util.Optional;

import static com.write.api.generated.jooq.tables.Users.USERS;

@UseRepository
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class JooqUserRepository extends JooqRepository implements IUserRepository {

    UserRepositoryMapper mapper;

    @Override
    @Retry(name = "database")
    public UserModel save(UserModel user) {
        return execute(() -> {
            user.setUpdatedAt(LocalDateTime.now());

            long expected = user.getVersion();
            UsersRecord record = mapper.toRecord(user);
            record.setVersion(expected + 1);

            int rows = dsl.executeUpdate(record, USERS.ID.eq(user.getId()).and(USERS.VERSION.eq(expected)));

            if (rows == 0) {
                if (existsById(user.getId())) {
                    throw new ConcurrentUpdateException("User was changed by another request");
                }

                throw new IllegalStateException(
                        "User not found: " + user.getId()
                );
            }

            if (rows > 1) {
                throw new IllegalStateException(
                        "More than one row affected"
                );
            }

            user.setVersion(expected + 1);
            return user;
        });
    }

    @Override
    @Retry(name = "database")
    public UserModel insert(UserModel user) {
        return execute(() -> {
            long id = idGen.nextId();
            LocalDateTime now = LocalDateTime.now();

            user.setId(id);
            user.setCreatedAt(now);
            user.setUpdatedAt(now);

            if (user.getVersion() == null) {
                user.setVersion(1L);
            }

            UsersRecord record = mapper.toRecord(user);

            int rows = dsl.executeInsert(record);

            if (rows != 1) {
                throw new RuntimeException("Failed to insert user");
            }

            return user;
        });
    }

    @Override
    @Retry(name = "database")
    public int deleteById(Long id) {
        return execute(() ->
                dsl.delete(USERS)
                        .where(USERS.ID.eq(id))
                        .execute()
        );
    }

    @Override
    @Retry(name = "database")
    public boolean existsByEmailIgnoreCase(String email) {
        return execute(() -> {
            Integer count = dsl
                    .selectCount()
                    .from(USERS)
                    .where(USERS.EMAIL.equalIgnoreCase(email))
                    .fetchOne(0, Integer.class);

            return count != null && count > 0;
        });
    }

    @Override
    @Retry(name = "database")
    public Optional<UserModel> findByEmailIgnoreCase(String email) {
        return execute(() ->
                dsl.selectFrom(USERS)
                        .where(USERS.EMAIL.equalIgnoreCase(email))
                        .fetchOptional()
                        .map(mapper::toDomain)
        );
    }

    @Override
    @Retry(name = "database")
    public Optional<UserModel> findByEmailForUpdate(String email) {
        // Trava pelo id: a busca por e-mail ignora maiúsculas, não usa índice e travaria a tabela inteira.
        return findByEmailIgnoreCase(email).flatMap(user -> execute(() ->
                dsl.selectFrom(USERS)
                        .where(USERS.ID.eq(user.getId()))
                        .forUpdate()
                        .fetchOptional()
                        .map(mapper::toDomain)
        ));
    }

    @Override
    @Retry(name = "database")
    public Optional<UserModel> findById(Long id) {
        return execute(() ->
                dsl.selectFrom(USERS)
                        .where(USERS.ID.eq(id))
                        .fetchOptional()
                        .map(mapper::toDomain)
        );
    }

    @Override
    @Retry(name = "database")
    public Optional<UserModel> findByRefreshToken(String refreshToken) {
        return execute(() ->
                dsl.selectFrom(USERS)
                        .where(USERS.REFRESH_TOKEN.eq(refreshToken))
                        .fetchOptional()
                        .map(mapper::toDomain)
        );
    }

    @Override
    @Retry(name = "database")
    public boolean existsById(Long id) {
        return execute(() ->
                dsl.fetchExists(
                        dsl.selectFrom(USERS)
                                .where(USERS.ID.eq(id))
                )
        );
    }
}