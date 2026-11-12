package br.com.fuelfinder.ranking.adapter.config;

import br.com.fuelfinder.fuel.application.port.in.QueryStationFuelsUseCase;
import br.com.fuelfinder.ranking.adapter.out.fuel.RankingPricesAdapter;
import br.com.fuelfinder.ranking.adapter.out.rating.ReviewRatingsAdapter;
import br.com.fuelfinder.ranking.adapter.out.station.RankingStationsAdapter;
import br.com.fuelfinder.ranking.application.port.in.RankStationsUseCase;
import br.com.fuelfinder.ranking.application.port.out.StationRatings;
import br.com.fuelfinder.ranking.application.service.RankingService;
import br.com.fuelfinder.ranking.domain.service.StationRanker;
import br.com.fuelfinder.ranking.domain.strategy.BestValueStrategy;
import br.com.fuelfinder.ranking.domain.strategy.CheapestStrategy;
import br.com.fuelfinder.ranking.domain.strategy.NearestStrategy;
import br.com.fuelfinder.review.application.port.in.QueryReviewsUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Ranking: rota autenticada pela regra padrao, sem
 * RouteAuthorization.
 */
@Configuration(proxyBeanMethods = false)
public class RankingConfiguration {

    @Bean
    public StationRanker stationRanker() {
        return new StationRanker(List.of(
                new CheapestStrategy(),
                new NearestStrategy(),
                new BestValueStrategy()
        ));
    }

    @Bean
    public StationRatings stationRatings(QueryReviewsUseCase reviews) {
        return new ReviewRatingsAdapter(reviews);
    }

    @Bean
    public RankStationsUseCase rankStationsUseCase(
            QueryStationsUseCase stations,
            QueryStationFuelsUseCase fuels,
            StationRatings ratings,
            StationRanker ranker
    ) {
        return new RankingService(
                new RankingStationsAdapter(stations),
                new RankingPricesAdapter(fuels),
                ratings,
                ranker
        );
    }
}
