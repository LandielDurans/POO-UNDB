-- FuelFinder - Identity
-- V8: trilha de auditoria das contas (2.2, 2.51, 2.54).
-- PostgreSQL
--
-- Registra quem promoveu ou rebaixou um ADMIN, quem
-- bloqueou ou desbloqueou uma conta e as trocas de
-- nome do perfil. As linhas nunca sao apagadas.

CREATE TABLE identity_account_events (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    actor_id UUID NOT NULL,
    action VARCHAR(32) NOT NULL,
    reason VARCHAR(32),
    note VARCHAR(300),
    previous_value VARCHAR(100),
    new_value VARCHAR(100),
    occurred_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_identity_account_events_user
        FOREIGN KEY (user_id)
        REFERENCES identity_users(id),

    CONSTRAINT fk_identity_account_events_actor
        FOREIGN KEY (actor_id)
        REFERENCES identity_users(id),

    CONSTRAINT ck_identity_account_events_action
        CHECK (
            action IN (
                'ADMIN_GRANTED',
                'ADMIN_REVOKED',
                'BLOCKED',
                'UNBLOCKED',
                'NAME_CHANGED'
            )
        ),

    CONSTRAINT ck_identity_account_events_reason
        CHECK (
            reason IS NULL
            OR reason IN (
                'ABUSIVE_BEHAVIOR',
                'SPAM',
                'FRAUD',
                'SECURITY_RISK',
                'OTHER'
            )
        ),

    -- So o bloqueio tem motivo, e ele e obrigatorio.
    CONSTRAINT ck_identity_account_events_block_reason
        CHECK ((action = 'BLOCKED') = (reason IS NOT NULL)),

    CONSTRAINT ck_identity_account_events_other_note
        CHECK (
            reason IS DISTINCT FROM 'OTHER'
            OR char_length(btrim(note)) > 0
        ),

    CONSTRAINT ck_identity_account_events_name_change
        CHECK (
            action <> 'NAME_CHANGED'
            OR (previous_value IS NOT NULL AND new_value IS NOT NULL)
        )
);

CREATE INDEX idx_identity_account_events_user
    ON identity_account_events (user_id, occurred_at DESC);
