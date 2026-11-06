package br.com.fuelfinder.navigation.domain.enums;

/**
 * Manobra de uma instrucao de navegacao.
 *
 * Nomes proprios do FuelFinder: nao dependem das
 * constantes do motor de rotas, que mudam entre versoes.
 */
public enum Maneuver {
    CONTINUE,
    TURN_SLIGHT_LEFT,
    TURN_LEFT,
    TURN_SHARP_LEFT,
    TURN_SLIGHT_RIGHT,
    TURN_RIGHT,
    TURN_SHARP_RIGHT,
    KEEP_LEFT,
    KEEP_RIGHT,
    U_TURN,
    U_TURN_LEFT,
    U_TURN_RIGHT,
    ENTER_ROUNDABOUT,
    LEAVE_ROUNDABOUT,
    FERRY,
    VIA_REACHED,
    ARRIVE,
    UNKNOWN
}
