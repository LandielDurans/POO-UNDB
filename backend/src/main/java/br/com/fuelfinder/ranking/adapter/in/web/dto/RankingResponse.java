package br.com.fuelfinder.ranking.adapter.in.web.dto;

import br.com.fuelfinder.ranking.application.model.PriceTag;
import br.com.fuelfinder.ranking.application.model.RankingItem;
import br.com.fuelfinder.ranking.application.model.StationRanking;
import br.com.fuelfinder.ranking.application.model.StationSummary;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * O ranking nao devolve a posicao enviada.
 */
@Schema(description = "Stations ranked by the chosen criterion, best first")
public record RankingResponse(

        @Schema(allowableValues = {"CHEAPEST", "NEAREST", "BEST_VALUE"})
        String criterion,

        @Schema(description = "Fuel compared, or null to compare all available fuels")
        String fuel,

        List<Item> items

) {

    public record Item(
            int position,
            Station station,
            @Schema(description = "Straight-line distance in meters")
            long distanceMeters,
            @Schema(allowableValues = {"COMPLETE", "PARTIAL", "MISSING"},
                    description = "Price information quality; PARTIAL and MISSING lose priority")
            String priceInfo,
            @Schema(description = "Price of the chosen fuel; null without a fuel filter")
            BigDecimal price,
            @Schema(description = "Without a fuel filter: 0.97 means 3% below the area average")
            Double relativePrice,
            List<Price> prices,
            @Schema(description = "Average rating from 1 to 5; null without reviews")
            BigDecimal averageRating,
            @Schema(description = "BEST_VALUE only: score from 0 to 100")
            Double score
    ) {
    }

    public record Station(
            UUID id,
            String name,
            String brand,
            Address address,
            Location location,
            @Schema(allowableValues = {"OPEN", "CLOSED", "TEMPORARILY_CLOSED"})
            String operatingStatus
    ) {
    }

    public record Address(String street, String city, String state) {
    }

    public record Location(double latitude, double longitude) {
    }

    public record Price(String fuel, BigDecimal price, boolean stale, boolean available) {
    }

    public static RankingResponse of(StationRanking ranking) {
        return new RankingResponse(
                ranking.criterion().name(),
                ranking.fuel(),
                ranking.items().stream().map(RankingResponse::item).toList()
        );
    }

    private static Item item(RankingItem item) {
        StationSummary station = item.station();

        return new Item(
                item.position(),
                new Station(
                        station.id(),
                        station.name(),
                        station.brand(),
                        new Address(station.street(), station.city(), station.state()),
                        new Location(station.latitude(), station.longitude()),
                        station.operatingStatus()
                ),
                Math.round(item.distanceMeters()),
                item.priceInfo().name(),
                item.price(),
                item.relativePrice(),
                item.prices().stream().map(RankingResponse::price).toList(),
                item.averageRating(),
                item.score()
        );
    }

    private static Price price(PriceTag tag) {
        return new Price(tag.fuel(), tag.price(), tag.stale(), tag.available());
    }
}
