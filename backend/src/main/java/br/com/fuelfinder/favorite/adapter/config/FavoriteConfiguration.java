package br.com.fuelfinder.favorite.adapter.config;

import br.com.fuelfinder.favorite.adapter.out.station.FavoriteStationsAdapter;
import br.com.fuelfinder.favorite.application.port.in.ManageFavoritesUseCase;
import br.com.fuelfinder.favorite.application.port.out.FavoriteRepository;
import br.com.fuelfinder.favorite.application.service.FavoriteService;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Favoritos: rotas autenticadas pela regra padrao, sem
 * RouteAuthorization.
 */
@Configuration(proxyBeanMethods = false)
public class FavoriteConfiguration {

    @Bean
    public ManageFavoritesUseCase manageFavoritesUseCase(
            FavoriteRepository repository,
            QueryStationsUseCase stations,
            Clock clock
    ) {
        return new FavoriteService(repository, new FavoriteStationsAdapter(stations), clock);
    }
}
