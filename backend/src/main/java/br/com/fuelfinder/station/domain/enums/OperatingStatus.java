package br.com.fuelfinder.station.domain.enums;

/**
 * Situacao de atendimento em um instante, derivada do
 * horario padrao e do fechamento temporario manual.
 */
public enum OperatingStatus {
    OPEN,
    CLOSED,
    TEMPORARILY_CLOSED
}
