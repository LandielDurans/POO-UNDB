package br.com.fuelfinder.navigation.application.exception;

import java.util.Objects;

/**
 * Falha do motor de rotas.
 *
 * Nunca carrega a excecao original como causa nem a
 * mensagem do motor: as duas podem conter coordenadas.
 * O diagnostico e montado so com status HTTP e nomes de
 * classe, para logs operacionais.
 */
public final class RoutingEngineException extends RuntimeException {

    private final RouteFailure failure;

    public RoutingEngineException(RouteFailure failure, String safeDiagnostic) {
        super(Objects.requireNonNull(failure, "Falha nao pode ser nula.").name()
                + (safeDiagnostic == null ? "" : ": " + safeDiagnostic));

        this.failure = failure;
    }

    public RouteFailure failure() {
        return failure;
    }
}
