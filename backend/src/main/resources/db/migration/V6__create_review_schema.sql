-- FuelFinder - Review
-- V6: avaliacoes de postos e moderacao (2.34 a 2.38).
-- PostgreSQL

-- Cada avaliacao tem quatro notas de 1 a 5 (2.35); a nota geral e a
-- media delas, calculada pelo backend (2.36). Nada e apagado: a
-- exclusao pelo autor e a remocao pelo ADMIN mudam o status.
CREATE TABLE review_reviews (
    id UUID PRIMARY KEY,
    station_id UUID NOT NULL,
    -- Conta do modulo identity (sem FK entre modulos).
    author_id UUID NOT NULL,
    service_score SMALLINT NOT NULL,
    cleanliness_score SMALLINT NOT NULL,
    fuel_quality_score SMALLINT NOT NULL,
    price_score SMALLINT NOT NULL,
    overall NUMERIC(3, 2) NOT NULL,
    comment VARCHAR(500),
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    deleted_at TIMESTAMPTZ,
    removed_at TIMESTAMPTZ,
    removed_by UUID,
    removal_reason VARCHAR(32),
    removal_note VARCHAR(300),
    version BIGINT NOT NULL DEFAULT 0,

    CONSTRAINT fk_review_station
        FOREIGN KEY (station_id)
        REFERENCES station_stations(id),

    CONSTRAINT ck_review_scores
        CHECK (
            service_score BETWEEN 1 AND 5
            AND cleanliness_score BETWEEN 1 AND 5
            AND fuel_quality_score BETWEEN 1 AND 5
            AND price_score BETWEEN 1 AND 5
            AND overall BETWEEN 1 AND 5
        ),

    CONSTRAINT ck_review_status
        CHECK (
            (status = 'ACTIVE' AND deleted_at IS NULL AND removed_at IS NULL)
            OR (status = 'DELETED' AND deleted_at IS NOT NULL AND removed_at IS NULL)
            OR (
                status = 'REMOVED'
                AND removed_at IS NOT NULL
                AND removed_by IS NOT NULL
                AND removal_reason IN (
                    'OFFENSIVE',
                    'SPAM',
                    'FALSE_INFORMATION',
                    'IRRELEVANT',
                    'OTHER'
                )
                AND (removal_reason <> 'OTHER' OR removal_note IS NOT NULL)
            )
        ),

    CONSTRAINT ck_review_timestamps
        CHECK (updated_at >= created_at)
);

-- Listagem e media do posto: so avaliacoes ativas.
CREATE INDEX idx_review_station_active
    ON review_reviews (station_id, created_at DESC)
    WHERE status = 'ACTIVE';

-- Intervalo minimo de 7 dias por autor e posto (2.34).
CREATE INDEX idx_review_author_station
    ON review_reviews (author_id, station_id, created_at DESC);

-- Moderacao administrativa auditada (2.38).
CREATE TABLE review_moderation_events (
    id UUID PRIMARY KEY,
    review_id UUID NOT NULL,
    action VARCHAR(16) NOT NULL,
    actor_id UUID NOT NULL,
    reason VARCHAR(32) NOT NULL,
    note VARCHAR(300),
    occurred_at TIMESTAMPTZ NOT NULL,

    CONSTRAINT fk_review_moderation_review
        FOREIGN KEY (review_id)
        REFERENCES review_reviews(id),

    CONSTRAINT ck_review_moderation_action
        CHECK (action IN ('REMOVED'))
);

CREATE INDEX idx_review_moderation_review
    ON review_moderation_events (review_id, occurred_at);
