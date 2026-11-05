package br.com.fuelfinder.navigation.adapter.config;

import br.com.fuelfinder.navigation.adapter.out.graphhopper.GraphHopperRoutingAdapter;
import br.com.fuelfinder.navigation.adapter.out.station.StationDestinationAdapter;
import br.com.fuelfinder.navigation.application.port.in.PlanRouteUseCase;
import br.com.fuelfinder.navigation.application.port.out.RoutingEngine;
import br.com.fuelfinder.navigation.application.port.out.StationDestinations;
import br.com.fuelfinder.navigation.application.service.RoutePlanningService;
import br.com.fuelfinder.station.application.port.in.QueryStationsUseCase;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;

/**
 * Navegacao: a rota exige login pela regra padrao da
 * seguranca (anyRequest().authenticated()), entao nao ha
 * RouteAuthorization aqui.
 */
@Configuration(proxyBeanMethods = false)
public class NavigationConfiguration {

    /**
     * Cliente montado a mao: nao ha RestClient.Builder
     * auto-configurado e nao vale uma dependencia nova.
     * Nenhuma conexao e aberta na subida da aplicacao.
     */
    @Bean
    public RoutingEngine graphHopperRoutingEngine(
            @Value("${app.navigation.graphhopper.base-url}") String baseUrl,
            @Value("${app.navigation.graphhopper.profile}") String profile,
            @Value("${app.navigation.graphhopper.locale}") String locale,
            @Value("${app.navigation.graphhopper.connect-timeout}") Duration connectTimeout,
            @Value("${app.navigation.graphhopper.read-timeout}") Duration readTimeout,
            @Value("${app.navigation.graphhopper.max-concurrent-requests}") int maxConcurrentRequests
    ) {
        // URL sem esquema ou sem host so falharia na primeira
        // rota; melhor nao subir.
        URI uri = URI.create(baseUrl);
        boolean httpScheme = "http".equalsIgnoreCase(uri.getScheme())
                || "https".equalsIgnoreCase(uri.getScheme());

        if (!httpScheme || uri.getHost() == null) {
            throw new IllegalStateException(
                    "app.navigation.graphhopper.base-url deve ser uma URL http(s) absoluta."
            );
        }

        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connectTimeout)
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(http);
        requestFactory.setReadTimeout(readTimeout);

        RestClient client = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();

        return new GraphHopperRoutingAdapter(client, profile, locale, maxConcurrentRequests);
    }

    @Bean
    public StationDestinations stationDestinations(QueryStationsUseCase stations) {
        return new StationDestinationAdapter(stations);
    }

    @Bean
    public PlanRouteUseCase planRouteUseCase(
            StationDestinations destinations,
            RoutingEngine routingEngine,
            Clock clock
    ) {
        return new RoutePlanningService(destinations, routingEngine, clock);
    }
}
