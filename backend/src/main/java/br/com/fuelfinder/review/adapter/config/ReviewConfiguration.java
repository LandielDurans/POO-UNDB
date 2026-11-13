package br.com.fuelfinder.review.adapter.config;

import br.com.fuelfinder.review.adapter.out.station.ReviewStationsAdapter;
import br.com.fuelfinder.review.application.port.in.ManageReviewsUseCase;
import br.com.fuelfinder.review.application.port.in.QueryReviewsUseCase;
import br.com.fuelfinder.review.application.port.out.ReviewRepository;
import br.com.fuelfinder.review.application.port.out.ReviewStations;
import br.com.fuelfinder.review.application.service.ReviewQueryService;
import br.com.fuelfinder.review.application.service.ReviewService;
import br.com.fuelfinder.shared.infrastructure.security.RouteAuthorization;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class ReviewConfiguration {

    @Bean
    public ReviewStations reviewStations(QueryStationsUseCase stations) {
        return new ReviewStationsAdapter(stations);
    }

    @Bean
    public ManageReviewsUseCase manageReviewsUseCase(
            ReviewRepository repository,
            ReviewStations stations,
            PlatformTransactionManager transactionManager,
            Clock clock,
            @Value("${app.review.min-interval}") Duration minInterval,
            @Value("${app.review.edit-window}") Duration editWindow
    ) {
        return new TransactionalManageReviewsUseCase(
                new ReviewService(repository, stations, minInterval, editWindow, clock),
                new TransactionTemplate(transactionManager)
        );
    }

    @Bean
    public QueryReviewsUseCase queryReviewsUseCase(
            ReviewRepository repository,
            ReviewStations stations,
            @Value("${app.review.edit-window}") Duration editWindow
    ) {
        return new ReviewQueryService(repository, stations, editWindow);
    }

    // Avaliacoes e medias sao publicas; publicar exige login
    // (regra padrao). Remocao fica em /api/v1/admin/**.
    @Bean
    public RouteAuthorization reviewRoutes() {
        return routes -> routes
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/stations/{id}/reviews",
                        "/api/v1/stations/{id}/reviews/summary"
                )
                .permitAll();
    }
}
