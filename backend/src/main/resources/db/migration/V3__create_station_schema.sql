-- FuelFinder - Station
-- V3: cadastro de postos com localizacao PostGIS e auditoria.
-- PostgreSQL + PostGIS

CREATE EXTENSION IF NOT EXISTS postgis;

-- Busca textual sem diferenciar acentos.
CREATE EXTENSION IF NOT EXISTS unaccent;

CREATE TABLE station_stations (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    cnpj VARCHAR(14) NOT NULL,
    brand VARCHAR(60),
    street VARCHAR(255) NOT NULL,
    city VARCHAR(100) NOT NULL,
    state CHAR(2) NOT NULL,

    -- WGS 84; geography mede distancias em metros.
    location GEOGRAPHY(POINT, 4326) NOT NULL,

    always_open BOOLEAN NOT NULL,
    opens_at TIME,
    closes_at TIME,

    status VARCHAR(16) NOT NULL,
    closed_since TIMESTAMPTZ,
    closure_reason VARCHAR(200),
    inactivated_at TIMESTAMPTZ,
    inactivation_reason VARCHAR(32),
    inactivation_note VARCHAR(300),

    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT ck_station_name
        CHECK (char_length(btrim(name)) BETWEEN 2 AND 120),

    -- 12 alfanumericos + 2 digitos (CNPJ alfanumerico desde 07/2026).
    CONSTRAINT ck_station_cnpj
        CHECK (cnpj ~ '^[0-9A-Z]{12}[0-9]{2}$'),

    CONSTRAINT ck_station_state
        CHECK (state ~ '^[A-Z]{2}$'),

    CONSTRAINT ck_station_opening_hours
        CHECK (
            (always_open AND opens_at IS NULL AND closes_at IS NULL)
            OR (
                NOT always_open
                AND opens_at IS NOT NULL
                AND closes_at IS NOT NULL
                AND opens_at <> closes_at
            )
        ),

    CONSTRAINT ck_station_status
        CHECK (status IN ('ACTIVE', 'INACTIVE')),

    CONSTRAINT ck_station_closure
        CHECK (
            (closed_since IS NULL AND closure_reason IS NULL)
            OR (
                status = 'ACTIVE'
                AND closed_since IS NOT NULL
                AND closure_reason IS NOT NULL
            )
        ),

    CONSTRAINT ck_station_inactivation
        CHECK (
            (
                status = 'INACTIVE'
                AND inactivated_at IS NOT NULL
                AND inactivation_reason IN (
                    'PERMANENTLY_CLOSED',
                    'DUPLICATE_REGISTRATION',
                    'INVALID_INFORMATION',
                    'INTERDICTED',
                    'OTHER'
                )
            )
            OR (
                status = 'ACTIVE'
                AND inactivated_at IS NULL
                AND inactivation_reason IS NULL
                AND inactivation_note IS NULL
            )
        ),

    CONSTRAINT ck_station_timestamps
        CHECK (updated_at >= created_at)
);

-- CNPJ e chave de negocio unica entre postos ativos:
-- um CNPJ inativado pode voltar em um novo cadastro.
CREATE UNIQUE INDEX uk_station_active_cnpj
    ON station_stations (cnpj)
    WHERE status = 'ACTIVE';

CREATE INDEX idx_station_location
    ON station_stations USING GIST (location);

-- Auditoria do dominio de postos (2.54): quem fez o que, quando.
CREATE TABLE station_audit_events (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL,
    action VARCHAR(32) NOT NULL,
    actor_id UUID NOT NULL,
    details VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_station_audit_station
        FOREIGN KEY (station_id)
        REFERENCES station_stations(id),

    CONSTRAINT ck_station_audit_action
        CHECK (
            action IN (
                'CREATED',
                'UPDATED',
                'TEMPORARILY_CLOSED',
                'REOPENED',
                'INACTIVATED'
            )
        )
);

CREATE INDEX idx_station_audit_station
    ON station_audit_events (station_id, occurred_at);
