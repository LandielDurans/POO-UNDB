-- FuelFinder - Favorite
-- V7: postos favoritos do usuario (2.40).
-- PostgreSQL

CREATE TABLE favorite_favorites (
    -- Conta do modulo identity (sem FK entre modulos).
    user_id UUID NOT NULL,
    station_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,

    PRIMARY KEY (user_id, station_id),

    CONSTRAINT fk_favorite_station
        FOREIGN KEY (station_id)
        REFERENCES station_stations(id)
);

CREATE INDEX idx_favorite_user_created
    ON favorite_favorites (user_id, created_at DESC);
