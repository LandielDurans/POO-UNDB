package br.com.fuelfinder.review.domain.enums;

public enum ReviewStatus {
    /** Publicada; entra na listagem e na media. */
    ACTIVE,
    /** Excluida pelo autor (2.37). */
    DELETED,
    /** Removida pelo ADMIN na moderacao (2.38). */
    REMOVED
}
