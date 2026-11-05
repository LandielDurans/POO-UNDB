package br.com.fuelfinder.navigation.application.exception;

import br.com.fuelfinder.navigation.application.model.ExternalNavigationLinks;

import java.util.Objects;

/**
 * Rota nao calculada. Leva os links externos do posto,
 * que continuam servindo quando o calculo falha.
 */
public final class RouteCalculationFailedException extends RuntimeException {

    private final RouteFailure failure;
    private final ExternalNavigationLinks fallbackLinks;

    public RouteCalculationFailedException(
            RouteFailure failure,
            ExternalNavigationLinks fallbackLinks
    ) {
        super("Rota nao calculada: " + Objects.requireNonNull(failure).name());

        this.failure = failure;
        this.fallbackLinks = Objects.requireNonNull(fallbackLinks);
    }

    public RouteFailure failure() {
        return failure;
    }

    public ExternalNavigationLinks fallbackLinks() {
        return fallbackLinks;
    }
}
