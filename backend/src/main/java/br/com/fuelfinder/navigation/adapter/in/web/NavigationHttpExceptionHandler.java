package br.com.fuelfinder.navigation.adapter.in.web;

import br.com.fuelfinder.navigation.adapter.in.web.dto.RouteResponse;
import br.com.fuelfinder.navigation.application.exception.DestinationNotFoundException;
import br.com.fuelfinder.navigation.application.exception.RouteCalculationFailedException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Duration;

/**
 * Erros da navegacao, com "code" estavel e textos fixos:
 * nada da requisicao (nem a posicao) volta na resposta.
 * Toda falha de calculo traz os links externos do posto.
 */
@RestControllerAdvice
public class NavigationHttpExceptionHandler {

    private final long retryAfterSeconds;

    public NavigationHttpExceptionHandler(
            @Value("${app.navigation.unavailable-retry-after}") Duration retryAfter
    ) {
        this.retryAfterSeconds = Math.max(1, retryAfter.toSeconds());
    }

    @ExceptionHandler(DestinationNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(DestinationNotFoundException exception) {
        ProblemDetail problem = problem(
                HttpStatus.NOT_FOUND,
                "Posto nao encontrado",
                "Posto nao encontrado ou inativo.",
                "STATION_NOT_FOUND"
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(RouteCalculationFailedException.class)
    public ResponseEntity<ProblemDetail> handleRouteFailure(
            RouteCalculationFailedException exception
    ) {
        ProblemDetail problem = switch (exception.failure()) {
            case ORIGIN_NOT_ROUTABLE -> problem(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "Origem fora da area de rotas",
                    "Nao ha rua conhecida perto da sua posicao na area coberta pelas rotas.",
                    "ORIGIN_NOT_ROUTABLE"
            );
            case DESTINATION_NOT_ROUTABLE -> problem(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "Posto fora da area de rotas",
                    "O posto esta fora da area coberta pelas rotas.",
                    "DESTINATION_NOT_ROUTABLE"
            );
            case NO_ROUTE -> problem(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    "Rota nao encontrada",
                    "Nao ha caminho de carro entre a sua posicao e o posto.",
                    "ROUTE_NOT_FOUND"
            );
            case ENGINE_UNAVAILABLE -> problem(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Rotas indisponiveis",
                    "O calculo de rotas esta indisponivel no momento. "
                            + "Tente de novo ou use um app externo.",
                    "ROUTING_UNAVAILABLE"
            );
            case ENGINE_TIMEOUT -> problem(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Tempo esgotado",
                    "O calculo da rota demorou demais. Tente de novo ou use um app externo.",
                    "ROUTING_TIMEOUT"
            );
        };

        problem.setProperty(
                "externalLinks",
                RouteResponse.ExternalLinks.of(exception.fallbackLinks())
        );

        ResponseEntity.BodyBuilder response = ResponseEntity
                .status(problem.getStatus())
                .cacheControl(CacheControl.noStore());

        if (problem.getStatus() == HttpStatus.SERVICE_UNAVAILABLE.value()) {
            response.header(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        }

        return response.body(problem);
    }

    private static ProblemDetail problem(
            HttpStatus status,
            String title,
            String detail,
            String code
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);

        return problem;
    }
}
