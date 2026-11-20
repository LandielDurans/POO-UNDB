-- FuelFinder - Identity
-- V9: recuperacao de senha por e-mail (2.3).
-- PostgreSQL
--
-- Como na verificacao de e-mail, o token bruto so
-- existe no e-mail enviado: aqui fica apenas o SHA-256.
-- Um pedido novo revoga os pendentes; usar o token
-- consome-o.

CREATE TABLE identity_password_reset_tokens (
    digest VARCHAR(64) PRIMARY KEY,
    user_id UUID NOT NULL,
    issued_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,

    CONSTRAINT fk_identity_reset_tokens_user
        FOREIGN KEY (user_id)
        REFERENCES identity_users(id),

    CONSTRAINT ck_identity_reset_tokens_digest
        CHECK (digest ~ '^[0-9a-f]{64}$'),

    CONSTRAINT ck_identity_reset_tokens_expiration
        CHECK (expires_at > issued_at),

    CONSTRAINT ck_identity_reset_tokens_consumed
        CHECK (consumed_at IS NULL OR consumed_at >= issued_at),

    CONSTRAINT ck_identity_reset_tokens_revoked
        CHECK (revoked_at IS NULL OR revoked_at >= issued_at),

    -- Consumido ou revogado, nunca os dois.
    CONSTRAINT ck_identity_reset_tokens_single_end
        CHECK (consumed_at IS NULL OR revoked_at IS NULL)
);

-- Ultimo pedido do usuario, para o intervalo minimo
-- entre e-mails.
CREATE INDEX idx_identity_reset_tokens_user
    ON identity_password_reset_tokens (user_id, issued_at DESC);

-- A troca de senha entra na auditoria da conta (V8).
ALTER TABLE identity_account_events
    DROP CONSTRAINT ck_identity_account_events_action;

ALTER TABLE identity_account_events
    ADD CONSTRAINT ck_identity_account_events_action
        CHECK (
            action IN (
                'ADMIN_GRANTED',
                'ADMIN_REVOKED',
                'BLOCKED',
                'UNBLOCKED',
                'NAME_CHANGED',
                'PASSWORD_RESET'
            )
        );
