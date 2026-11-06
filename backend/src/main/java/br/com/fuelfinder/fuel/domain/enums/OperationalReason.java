package br.com.fuelfinder.fuel.domain.enums;

/**
 * Justificativas operacionais (2.25), usadas na
 * indisponibilidade e, opcionalmente, nos precos.
 */
public enum OperationalReason {
    /** Manutencao. */
    MAINTENANCE,
    /** Falta temporaria de combustivel. */
    TEMPORARY_SHORTAGE,
    /** Fechamento temporario. */
    TEMPORARY_CLOSURE,
    /** Atualizacao pendente por questao operacional. */
    PENDING_OPERATIONAL_UPDATE,
    /** Exige descricao. */
    OTHER
}
