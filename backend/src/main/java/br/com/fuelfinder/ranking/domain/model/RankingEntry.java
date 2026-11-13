package br.com.fuelfinder.ranking.domain.model;

import br.com.fuelfinder.ranking.domain.enums.PriceInfo;

import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Candidato com os valores comparaveis ja calculados.
 *
 * @param priceIndex preco comparavel: com filtro, o preco do
 *                   combustivel; sem filtro, a media de "preco /
 *                   media da regiao" dos combustiveis do posto
 *                   (1,00 = na media). Nulo sem preco.
 * @param coverage   fracao dos combustiveis comparados que o posto
 *                   tem disponiveis, de 0 a 1
 */
public record RankingEntry(
        RankingCandidate candidate,
        Double priceIndex,
        double coverage,
        PriceInfo priceInfo
) {

    public RankingEntry {
        Objects.requireNonNull(candidate, "Candidato nao pode ser nulo.");
        Objects.requireNonNull(priceInfo, "Informacao de preco nao pode ser nula.");

        if (coverage < 0 || coverage > 1) {
            throw new IllegalArgumentException("Cobertura deve estar entre 0 e 1.");
        }
    }

    public boolean hasPrice() {
        return priceIndex != null;
    }

    public OptionalDouble price() {
        return priceIndex == null ? OptionalDouble.empty() : OptionalDouble.of(priceIndex);
    }

    public double distanceMeters() {
        return candidate.distanceMeters();
    }
}
