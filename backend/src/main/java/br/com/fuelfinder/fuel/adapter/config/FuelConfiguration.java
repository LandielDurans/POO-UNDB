package br.com.fuelfinder.fuel.adapter.config;

import br.com.fuelfinder.fuel.adapter.out.station.FuelStationsAdapter;
import br.com.fuelfinder.fuel.application.plausibility.CityAverageReference;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityPolicy;
import br.com.fuelfinder.fuel.application.plausibility.StationHistoryReference;
import br.com.fuelfinder.fuel.application.port.in.ManageStationFuelsUseCase;
import br.com.fuelfinder.fuel.application.port.in.QueryStationFuelsUseCase;
import br.com.fuelfinder.fuel.application.port.out.FuelStations;
import br.com.fuelfinder.fuel.application.port.out.PriceStatistics;
import br.com.fuelfinder.fuel.application.port.out.StationFuelRepository;
import br.com.fuelfinder.fuel.application.service.StationFuelQueryService;
import br.com.fuelfinder.fuel.application.service.StationFuelService;
import br.com.fuelfinder.shared.infrastructure.security.RouteAuthorization;
import br.com.fuelfinder.station.application.port.in.FindManagedStationUseCase;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Combustiveis e precos. As rotas do gerente ficam sob
 * /api/v1/manager/**, protegidas pela regra do modulo de
 * postos.
 */
@Configuration(proxyBeanMethods = false)
public class FuelConfiguration {

    @Bean
    public FuelStations fuelStations(
            QueryStationsUseCase stations,
            FindManagedStationUseCase managed
    ) {
        return new FuelStationsAdapter(stations, managed);
    }

    /**
     * Referencias em ordem (2.23): a media recente do
     * posto e, sem ela, a da cidade. A ANP entra aqui
     * quando a importacao existir.
     */
    @Bean
    public PlausibilityPolicy plausibilityPolicy(
            FuelStations stations,
            PriceStatistics statistics,
            Clock clock,
            @Value("${app.fuel.plausibility.window}") Duration window,
            @Value("${app.fuel.plausibility.max-deviation}") BigDecimal maxDeviation
    ) {
        return new PlausibilityPolicy(
                List.of(
                        new StationHistoryReference(statistics, window, clock),
                        new CityAverageReference(stations, statistics, window, clock)
                ),
                maxDeviation
        );
    }

    @Bean
    public ManageStationFuelsUseCase manageStationFuelsUseCase(
            StationFuelRepository repository,
            FuelStations stations,
            PlausibilityPolicy plausibility,
            Clock clock,
            @Value("${app.fuel.stale-after}") Duration staleAfter
    ) {
        return new StationFuelService(repository, stations, plausibility, staleAfter, clock);
    }

    @Bean
    public QueryStationFuelsUseCase queryStationFuelsUseCase(
            StationFuelRepository repository,
            FuelStations stations,
            Clock clock,
            @Value("${app.fuel.stale-after}") Duration staleAfter
    ) {
        return new StationFuelQueryService(repository, stations, staleAfter, clock);
    }

    // Precos, historico e calculo de litros sao publicos (2.13).
    @Bean
    public RouteAuthorization fuelRoutes() {
        return routes -> routes
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/stations/{id}/fuels",
                        "/api/v1/stations/{id}/fuels/{fuel}/history",
                        "/api/v1/stations/{id}/fuels/{fuel}/estimate"
                )
                .permitAll();
    }
}
