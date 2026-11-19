package br.com.fuelfinder.identity.domain.enums;

/**
 * Motivo do bloqueio de uma conta pelo ADMIN. OTHER
 * exige uma observacao.
 */
public enum BlockReason {
    ABUSIVE_BEHAVIOR,
    SPAM,
    FRAUD,
    SECURITY_RISK,
    OTHER
}
