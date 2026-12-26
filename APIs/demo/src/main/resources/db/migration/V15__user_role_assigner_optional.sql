-- Quem atribuiu o papel é só histórico: não pode impedir a exclusão da conta.
-- Nulo quer dizer que foi o próprio sistema.
ALTER TABLE user_roles DROP FOREIGN KEY fk_user_roles_assigned_by_user_id;

ALTER TABLE user_roles MODIFY COLUMN assigned_by_user_id BIGINT NULL;

ALTER TABLE user_roles
    ADD CONSTRAINT fk_user_roles_assigned_by_user_id
        FOREIGN KEY (assigned_by_user_id)
        REFERENCES users(id)
        ON DELETE SET NULL;
