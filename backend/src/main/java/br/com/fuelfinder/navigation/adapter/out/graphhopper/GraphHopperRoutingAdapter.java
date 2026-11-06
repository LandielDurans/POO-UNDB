package br.com.fuelfinder.navigation.adapter.out.graphhopper;

import br.com.fuelfinder.navigation.adapter.out.graphhopper.dto.GhErrorResponse;
import br.com.fuelfinder.navigation.adapter.out.graphhopper.dto.GhRouteRequest;
import br.com.fuelfinder.navigation.adapter.out.graphhopper.dto.GhRouteResponse;
import br.com.fuelfinder.navigation.application.exception.RouteFailure;
import br.com.fuelfinder.navigation.application.exception.RoutingEngineException;
import br.com.fuelfinder.navigation.application.port.out.RoutingEngine;
import br.com.fuelfinder.navigation.domain.model.Route;
import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Objects;
import java.util.concurrent.Semaphore;

/**
 * Roteamento pelo GraphHopper auto-hospedado (POST /route).
 *
 * Privacidade: so POST (o GET registra os pontos no log
 * do GraphHopper); usa exchange() em vez de retrieve(),
 * porque o tratamento padrao copia o corpo do erro, que
 * traz coordenadas, para a mensagem da excecao; e os logs
 * daqui levam so o tipo da falha.
 *
 * Carga: no maximo maxConcurrentRequests chamadas ao
 * mesmo tempo. Acima disso responde indisponivel na hora,
 * em vez de enfileirar e derrubar o GraphHopper.
 */
public final class GraphHopperRoutingAdapter implements RoutingEngine {

    private static final Logger log =
            LoggerFactory.getLogger(GraphHopperRoutingAdapter.class);

    private final RestClient client;
    private final String profile;
    private final String locale;
    private final Semaphore permits;

    public GraphHopperRoutingAdapter(
            RestClient client,
            String profile,
            String locale,
            int maxConcurrentRequests
    ) {
        this.client = Objects.requireNonNull(client);
        this.profile = Objects.requireNonNull(profile);
        this.locale = Objects.requireNonNull(locale);

        if (maxConcurrentRequests < 1) {
            throw new IllegalArgumentException(
                    "Limite de chamadas simultaneas deve ser positivo."
            );
        }

        this.permits = new Semaphore(maxConcurrentRequests);
    }

    @Override
    public Route route(Coordinate origin, Coordinate destination) {
        Objects.requireNonNull(origin, "Origem nao pode ser nula.");
        Objects.requireNonNull(destination, "Destino nao pode ser nulo.");

        if (!permits.tryAcquire()) {
            throw failed(new RoutingEngineException(
                    RouteFailure.ENGINE_UNAVAILABLE,
                    "limite de chamadas simultaneas atingido"
            ), System.nanoTime());
        }

        long startedAt = System.nanoTime();

        try {
            GhRouteResponse response = client.post()
                    .uri("/route")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(GhRouteRequest.of(
                            origin.latitude(),
                            origin.longitude(),
                            destination.latitude(),
                            destination.longitude(),
                            profile,
                            locale
                    ))
                    .exchangeForRequiredValue((request, reply) -> {
                        int status = reply.getStatusCode().value();

                        if (status == 200) {
                            return reply.bodyTo(GhRouteResponse.class);
                        }

                        if (status == 400) {
                            throw GraphHopperMapping.classify(
                                    reply.bodyTo(GhErrorResponse.class)
                            );
                        }

                        throw new RoutingEngineException(
                                RouteFailure.ENGINE_UNAVAILABLE,
                                "HTTP " + status
                        );
                    });

            return GraphHopperMapping.toRoute(response);
        } catch (RoutingEngineException failure) {
            throw failed(failure, startedAt);
        } catch (ResourceAccessException ioFailure) {
            throw failed(new RoutingEngineException(
                    isReadTimeout(ioFailure)
                            ? RouteFailure.ENGINE_TIMEOUT
                            : RouteFailure.ENGINE_UNAVAILABLE,
                    rootCauseType(ioFailure)
            ), startedAt);
        } catch (RuntimeException clientFailure) {
            // Ex.: corpo que nao e JSON valido. So o tipo,
            // nunca a mensagem.
            throw failed(new RoutingEngineException(
                    RouteFailure.ENGINE_UNAVAILABLE,
                    clientFailure.getClass().getSimpleName()
            ), startedAt);
        } finally {
            permits.release();
        }
    }

    private static RoutingEngineException failed(
            RoutingEngineException failure,
            long startedAt
    ) {
        long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000;

        switch (failure.failure()) {
            // Falhas do motor interessam a operacao.
            case ENGINE_UNAVAILABLE, ENGINE_TIMEOUT -> log.warn(
                    "Roteamento falhou: {} ({} ms).",
                    failure.getMessage(),
                    elapsedMillis
            );
            // Pontos fora do mapa e sem caminho sao do uso normal.
            default -> log.debug(
                    "Rota nao encontrada: {} ({} ms).",
                    failure.failure(),
                    elapsedMillis
            );
        }

        return failure;
    }

    // Tempo de leitura esgotado; tempo de conexao esgotado
    // conta como motor fora do ar.
    private static boolean isReadTimeout(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpConnectTimeoutException) {
                return false;
            }

            if (cause instanceof HttpTimeoutException) {
                return true;
            }
        }

        return false;
    }

    private static String rootCauseType(Throwable failure) {
        Throwable root = failure;

        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }

        return root.getClass().getSimpleName();
    }
}
