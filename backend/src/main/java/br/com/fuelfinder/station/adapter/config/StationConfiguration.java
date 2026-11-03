package br.com.fuelfinder.station.adapter.config;

import br.com.fuelfinder.shared.infrastructure.security.RouteAuthorization;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.application.service.StationAdministrationService;
import br.com.fuelfinder.station.application.service.StationQueryService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.time.Clock;
import java.time.ZoneId;

@Configuration(proxyBeanMethods = false)
public class StationConfiguration {

    @Bean
    public ManageStationsUseCase manageStationsUseCase(
            StationRepository repository,
            Clock clock
    ) {
        return new StationAdministrationService(repository, clock);
    }

    @Bean
    public QueryStationsUseCase queryStationsUseCase(
            StationRepository repository,
            Clock clock,
            @Value("${app.station.timezone}") ZoneId stationZone
    ) {
        return new StationQueryService(repository, clock, stationZone);
    }

    /**
     * Visitantes pesquisam e veem postos; proximidade
     * e distancia exigem login (especificacao 2.13).
     * Rotas de admin ficam sob /api/v1/admin/**.
     */
    @Bean
    public RouteAuthorization stationRoutes() {
        return routes -> routes
                // Antes de /{id}: "nearby" nao e um id.
                .requestMatchers(HttpMethod.GET, "/api/v1/stations/nearby")
                .authenticated()
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/stations",
                        "/api/v1/stations/{id}"
                )
                .permitAll();
    }
}
