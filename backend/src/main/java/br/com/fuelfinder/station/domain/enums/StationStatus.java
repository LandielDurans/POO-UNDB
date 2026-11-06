package br.com.fuelfinder.station.domain.enums;

/**
 * Ciclo de vida do cadastro. Postos nunca sao
 * excluidos fisicamente: inativar preserva o historico.
 */
public enum StationStatus {
    ACTIVE,
    INACTIVE
}
