package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.application.model.StationPage;

import java.util.List;

public record StationPageResponse(
        List<StationResponse> items,
        int page,
        int size,
        long total
) {
    public static StationPageResponse of(StationPage page) {
        return new StationPageResponse(
                page.items().stream().map(StationResponse::of).toList(),
                page.page(),
                page.size(),
                page.total()
        );
    }
}
