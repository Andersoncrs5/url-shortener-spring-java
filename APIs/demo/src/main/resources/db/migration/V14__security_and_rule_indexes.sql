-- A partir desta versão refresh_token guarda SHA-256. Os valores antigos estavam em texto puro
-- e não servem mais: quem estiver logado faz login de novo.
-- [jooq ignore start]
UPDATE users SET refresh_token = NULL WHERE refresh_token IS NOT NULL;
-- [jooq ignore stop]

-- url_id já faz parte do hash e uk_url_redirect_rules_hash cobre a busca.
DROP INDEX uk_rule_hash ON url_redirect_rules;
DROP INDEX idx_url_redirect_rules_rule_hash ON url_redirect_rules;
