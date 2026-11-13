package br.com.fuelfinder.review.domain.enums;

/**
 * Motivos de moderacao (2.39): OFENSA, SPAM,
 * INFORMACAO_FALSA, CONTEUDO_IRRELEVANTE e OUTRO.
 */
public enum ModerationReason {
    OFFENSIVE,
    SPAM,
    FALSE_INFORMATION,
    IRRELEVANT,
    /** Exige observacao. */
    OTHER
}
