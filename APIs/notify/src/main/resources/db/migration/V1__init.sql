CREATE TABLE notifications (
    event_id   VARCHAR(64)  NOT NULL PRIMARY KEY,
    recipient  VARCHAR(255) NOT NULL,
    channel    VARCHAR(20)  NOT NULL,
    template   VARCHAR(100) NOT NULL,
    subject    VARCHAR(255) NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    error      VARCHAR(500),
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_notifications_status (status, updated_at),
    INDEX idx_notifications_recipient (recipient)
);

-- Cópias do serviço de escrita. Sem chave estrangeira nem unicidade: quem garante isso é a origem, e aqui as
-- mudanças de tabelas e linhas diferentes chegam fora de ordem.
CREATE TABLE users (
    id             BIGINT       NOT NULL PRIMARY KEY,
    name           VARCHAR(255),
    email          VARCHAR(255),
    active         TINYINT(1)   NOT NULL,
    email_verified TINYINT(1)   NOT NULL,
    blocked_at     DATETIME(6),
    committed_at   BIGINT       NOT NULL
);

CREATE TABLE roles (
    id           BIGINT     NOT NULL PRIMARY KEY,
    name         VARCHAR(255),
    description  TEXT,
    active       TINYINT(1) NOT NULL,
    committed_at BIGINT     NOT NULL
);

CREATE TABLE user_roles (
    id           BIGINT NOT NULL PRIMARY KEY,
    user_id      BIGINT NOT NULL,
    role_id      BIGINT NOT NULL,
    committed_at BIGINT NOT NULL,
    INDEX idx_user_roles_user (user_id)
);
