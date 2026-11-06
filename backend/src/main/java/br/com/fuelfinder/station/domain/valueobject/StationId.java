package br.com.fuelfinder.station.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record StationId(UUID value) {

    public StationId {
        Objects.requireNonNull(value, "StationId nao pode ser nulo.");
    }

    public static StationId newId() {
        return new StationId(UUID.randomUUID());
    }

    public static StationId from(UUID value) {
        return new StationId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
