package br.com.fuelfinder.ranking.domain.model;

import java.util.Objects;

/**
 * @param position posicao no ranking, a partir de 1
 * @param score    nota de 0 a 100 do custo-beneficio; nula nas
 *                 outras estrategias e para quem nao tem preco
 */
public record RankedStation(int position, RankingEntry entry, Double score) {

    public RankedStation {
        Objects.requireNonNull(entry, "Entrada nao pode ser nula.");

        if (position < 1) {
            throw new IllegalArgumentException("Posicao deve comecar em 1.");
        }
    }
}
