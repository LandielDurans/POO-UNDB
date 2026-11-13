package br.com.fuelfinder.ranking.domain.enums;

/**
 * Qualidade da informacao de preco de um posto no
 * ranking (2.32, 2.33).
 */
public enum PriceInfo {
    /** Tem preco disponivel de tudo que se compara. */
    COMPLETE,
    /** Sem filtro de combustivel: falta algum combustivel vendido na regiao. */
    PARTIAL,
    /** Nenhum preco disponivel para comparar. */
    MISSING
}
