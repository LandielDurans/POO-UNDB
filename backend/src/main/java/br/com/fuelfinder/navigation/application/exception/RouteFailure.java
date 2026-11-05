package br.com.fuelfinder.navigation.application.exception;

/**
 * Motivo de uma rota nao calculada.
 */
public enum RouteFailure {

    /** Origem fora do mapa carregado ou longe de qualquer rua. */
    ORIGIN_NOT_ROUTABLE,

    /** Posto fora do mapa carregado ou longe de qualquer rua. */
    DESTINATION_NOT_ROUTABLE,

    /** Nao existe caminho de carro entre os dois pontos. */
    NO_ROUTE,

    /** Motor de rotas fora do ar, importando o mapa, sobrecarregado ou com erro. */
    ENGINE_UNAVAILABLE,

    /** Motor de rotas nao respondeu a tempo. */
    ENGINE_TIMEOUT
}
