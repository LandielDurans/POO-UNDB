package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Pontos do grafico de evolucao do preco (2.20), do mais
 * antigo ao mais recente.
 */
public record PriceHistoryResponse(UUID stationId, FuelType fuel, int days, List<Point> points) {

    public record Point(BigDecimal price, BigDecimal previousPrice, Instant changedAt) {
    }
}
