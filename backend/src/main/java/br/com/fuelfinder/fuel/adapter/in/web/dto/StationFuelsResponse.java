package br.com.fuelfinder.fuel.adapter.in.web.dto;

import java.util.List;
import java.util.UUID;

public record StationFuelsResponse(UUID stationId, List<FuelResponse> fuels) {
}
