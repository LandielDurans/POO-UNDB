package br.com.fuelfinder.ranking.application.model;

import br.com.fuelfinder.ranking.domain.enums.PriceInfo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Uma linha do ranking.
 *
 * @param price         preco do combustivel escolhido; nulo sem filtro
 * @param relativePrice sem filtro: 0,97 = 3% abaixo da media da regiao
 * @param averageRating nula enquanto o posto nao tiver avaliacoes
 * @param score         nota do custo-beneficio, de 0 a 100
 */
public record RankingItem(
        int position,
        StationSummary station,
        double distanceMeters,
        PriceInfo priceInfo,
        BigDecimal price,
        Double relativePrice,
        List<PriceTag> prices,
        BigDecimal averageRating,
        Double score
) {

    public RankingItem {
        Objects.requireNonNull(station, "Posto nao pode ser nulo.");
        Objects.requireNonNull(priceInfo, "Informacao de preco nao pode ser nula.");
        prices = List.copyOf(prices);
    }
}
