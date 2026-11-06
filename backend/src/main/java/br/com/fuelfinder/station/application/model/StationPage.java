package br.com.fuelfinder.station.application.model;

import java.util.List;
import java.util.Objects;

public record StationPage(List<StationView> items, int page, int size, long total) {

    public StationPage {
        items = List.copyOf(Objects.requireNonNull(items));
    }
}
