-- FuelFinder - Fuel
-- V5: combustiveis, precos, historico e disponibilidade (2.17 a 2.25).
-- PostgreSQL

-- Um combustivel oferecido por um posto: preco atual e disponibilidade.
-- O primeiro preco publicado cria a linha.
CREATE TABLE fuel_station_fuels (
    station_id UUID NOT NULL,
    fuel VARCHAR(32) NOT NULL,
    -- R$ por litro, ate 3 casas (ex.: 5,899).
    price NUMERIC(5, 3) NOT NULL,
    price_updated_at TIMESTAMPTZ NOT NULL,
    available BOOLEAN NOT NULL,
    unavailable_since TIMESTAMPTZ,
    unavailable_reason VARCHAR(32),
    unavailable_note VARCHAR(300),
    version BIGINT NOT NULL DEFAULT 0,

    PRIMARY KEY (station_id, fuel),

    CONSTRAINT fk_fuel_station_fuels_station
        FOREIGN KEY (station_id)
        REFERENCES station_stations(id),

    CONSTRAINT ck_fuel_type
        CHECK (
            fuel IN (
                'REGULAR_GASOLINE',
                'PREMIUM_GASOLINE',
                'DIESEL',
                'DIESEL_S10',
                'ETHANOL'
            )
        ),

    CONSTRAINT ck_fuel_price
        CHECK (price > 0),

    -- Indisponivel sempre tem motivo (2.18); OTHER exige descricao (2.25).
    CONSTRAINT ck_fuel_availability
        CHECK (
            (
                available
                AND unavailable_since IS NULL
                AND unavailable_reason IS NULL
                AND unavailable_note IS NULL
            )
            OR (
                NOT available
                AND unavailable_since IS NOT NULL
                AND unavailable_reason IN (
                    'MAINTENANCE',
                    'TEMPORARY_SHORTAGE',
                    'TEMPORARY_CLOSURE',
                    'PENDING_OPERATIONAL_UPDATE',
                    'OTHER'
                )
                AND (unavailable_reason <> 'OTHER' OR unavailable_note IS NOT NULL)
            )
        )
);

-- Media da cidade: precos atuais por combustivel.
CREATE INDEX idx_fuel_station_fuels_fuel
    ON fuel_station_fuels (fuel, price_updated_at);

-- Cada preco publicado (2.19, 2.20): consulta, graficos, plausibilidade
-- e auditoria. Nada e apagado.
CREATE TABLE fuel_price_history (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL,
    fuel VARCHAR(32) NOT NULL,
    previous_price NUMERIC(5, 3),
    new_price NUMERIC(5, 3) NOT NULL,
    changed_by UUID NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL,
    justification VARCHAR(32),
    justification_note VARCHAR(300),
    -- Preco fora da faixa publicado com confirmacao explicita (2.23).
    outlier_confirmed BOOLEAN NOT NULL,
    reference_price NUMERIC(5, 3),
    reference_source VARCHAR(32),

    CONSTRAINT fk_fuel_price_history_fuel
        FOREIGN KEY (station_id, fuel)
        REFERENCES fuel_station_fuels(station_id, fuel),

    CONSTRAINT ck_fuel_price_history_prices
        CHECK (new_price > 0 AND (previous_price IS NULL OR previous_price > 0)),

    CONSTRAINT ck_fuel_price_history_justification
        CHECK (
            (justification IS NULL AND justification_note IS NULL)
            OR (
                justification IN (
                    'MAINTENANCE',
                    'TEMPORARY_SHORTAGE',
                    'TEMPORARY_CLOSURE',
                    'PENDING_OPERATIONAL_UPDATE',
                    'OTHER'
                )
                AND (justification <> 'OTHER' OR justification_note IS NOT NULL)
            )
        ),

    CONSTRAINT ck_fuel_price_history_reference
        CHECK (
            (reference_price IS NULL AND reference_source IS NULL)
            OR (
                reference_price > 0
                AND reference_source IN ('STATION_HISTORY', 'CITY_AVERAGE')
            )
        ),

    CONSTRAINT ck_fuel_price_history_outlier
        CHECK (NOT outlier_confirmed OR reference_price IS NOT NULL)
);

CREATE INDEX idx_fuel_price_history_station_fuel
    ON fuel_price_history (station_id, fuel, changed_at);

-- Auditoria do dominio de combustiveis (2.54): precos fora do padrao
-- (recusados e confirmados) e mudancas de disponibilidade.
CREATE TABLE fuel_audit_events (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL,
    fuel VARCHAR(32) NOT NULL,
    action VARCHAR(32) NOT NULL,
    actor_id UUID NOT NULL,
    details VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_fuel_audit_station
        FOREIGN KEY (station_id)
        REFERENCES station_stations(id),

    CONSTRAINT ck_fuel_audit_action
        CHECK (
            action IN (
                'OUTLIER_FLAGGED',
                'OUTLIER_CONFIRMED',
                'MARKED_UNAVAILABLE',
                'REACTIVATED'
            )
        )
);

CREATE INDEX idx_fuel_audit_station
    ON fuel_audit_events (station_id, occurred_at);
