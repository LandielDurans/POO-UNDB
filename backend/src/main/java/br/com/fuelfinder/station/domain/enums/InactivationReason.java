package br.com.fuelfinder.station.domain.enums;

/**
 * Motivos de inativacao da especificacao (2.46):
 * ENCERRADO_PERMANENTEMENTE, CADASTRO_DUPLICADO,
 * INFORMACOES_INVALIDAS, INTERDICAO e OUTRO.
 */
public enum InactivationReason {
    PERMANENTLY_CLOSED,
    DUPLICATE_REGISTRATION,
    INVALID_INFORMATION,
    INTERDICTED,
    OTHER
}
