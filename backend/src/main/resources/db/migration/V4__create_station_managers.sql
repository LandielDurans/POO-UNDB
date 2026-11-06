-- FuelFinder - Station
-- V4: vinculo entre gerente e posto (2.6 a 2.8).
-- PostgreSQL

-- Cada linha e um periodo de um gerente em um posto. Nada e apagado:
-- a tabela e o historico de gerentes para auditoria (2.54).
CREATE TABLE station_managers (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL,
    -- Conta do modulo identity (sem FK entre modulos, como actor_id).
    user_id UUID NOT NULL,
    assigned_at TIMESTAMPTZ NOT NULL,
    assigned_by UUID NOT NULL,
    ended_at TIMESTAMPTZ,
    ended_by UUID,
    end_reason VARCHAR(32),
    end_note VARCHAR(300),

    CONSTRAINT fk_station_managers_station
        FOREIGN KEY (station_id)
        REFERENCES station_stations(id),

    CONSTRAINT ck_station_managers_ending
        CHECK (
            (
                ended_at IS NULL
                AND ended_by IS NULL
                AND end_reason IS NULL
                AND end_note IS NULL
            )
            OR (
                ended_at IS NOT NULL
                AND ended_by IS NOT NULL
                AND ended_at >= assigned_at
                AND end_reason IN (
                    'DISMISSED',
                    'FIRED',
                    'ROLE_CHANGE',
                    'REPLACED',
                    'STATION_INACTIVATED',
                    'OTHER'
                )
            )
        ),

    CONSTRAINT ck_station_managers_other_note
        CHECK (end_reason IS DISTINCT FROM 'OTHER' OR end_note IS NOT NULL)
);

-- No MVP (2.7): um gerente ativo por posto e um posto por gerente.
CREATE UNIQUE INDEX uk_station_managers_active_station
    ON station_managers (station_id)
    WHERE ended_at IS NULL;

CREATE UNIQUE INDEX uk_station_managers_active_user
    ON station_managers (user_id)
    WHERE ended_at IS NULL;

CREATE INDEX idx_station_managers_station
    ON station_managers (station_id, assigned_at);

-- Novas acoes na auditoria do posto.
ALTER TABLE station_audit_events
    DROP CONSTRAINT ck_station_audit_action;

ALTER TABLE station_audit_events
    ADD CONSTRAINT ck_station_audit_action
        CHECK (
            action IN (
                'CREATED',
                'UPDATED',
                'TEMPORARILY_CLOSED',
                'REOPENED',
                'INACTIVATED',
                'MANAGER_ASSIGNED',
                'MANAGER_REPLACED',
                'MANAGER_REMOVED'
            )
        );
