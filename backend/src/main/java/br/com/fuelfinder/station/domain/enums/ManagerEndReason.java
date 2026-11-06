package br.com.fuelfinder.station.domain.enums;

/**
 * Motivo do fim do vinculo de um gerente (2.8).
 */
public enum ManagerEndReason {
    /** Desligamento. */
    DISMISSED,
    /** Demissao. */
    FIRED,
    /** Mudanca de funcao. */
    ROLE_CHANGE,
    /** Substituicao do responsavel. */
    REPLACED,
    /** Automatico, quando o posto e inativado. */
    STATION_INACTIVATED,
    /** Exige observacao. */
    OTHER
}
