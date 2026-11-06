package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.application.model.StationManagerView;

import java.time.Instant;
import java.util.UUID;

public record StationManagerResponse(UUID userId, String name, String email, Instant since) {

    public static StationManagerResponse of(StationManagerView view) {
        return new StationManagerResponse(view.userId(), view.name(), view.email(), view.since());
    }
}
