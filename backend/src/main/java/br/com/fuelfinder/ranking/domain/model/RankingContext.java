package br.com.fuelfinder.ranking.domain.model;

import br.com.fuelfinder.ranking.domain.enums.PriceInfo;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.stream.Stream;

/**
 * Os candidatos de um ranking com os valores que as
 * estrategias comparam, e os limites (minimo e maximo)
 * usados para normalizar o custo-beneficio.
 *
 * Sem filtro de combustivel (2.32), precos de
 * combustiveis diferentes viram comparaveis pela razao
 * com a media da regiao: um posto 3% abaixo da media na
 * gasolina e no etanol tem indice 0,97.
 */
public final class RankingContext {

    private final String fuel;
    private final List<RankingEntry> entries;

    private RankingContext(String fuel, List<RankingEntry> entries) {
        this.fuel = fuel;
        this.entries = List.copyOf(entries);
    }

    /**
     * @param fuel combustivel escolhido, ou nulo para comparar
     *             todos os disponiveis
     */
    public static RankingContext of(List<RankingCandidate> candidates, String fuel) {
        Objects.requireNonNull(candidates, "Candidatos nao podem ser nulos.");

        return new RankingContext(
                fuel,
                fuel == null ? withoutFilter(candidates) : withFilter(candidates, fuel)
        );
    }

    public List<RankingEntry> entries() {
        return entries;
    }

    public String fuel() {
        return fuel;
    }

    // Limites so entre quem disputa de verdade: com preco e
    // nao fechado temporariamente.
    public OptionalDouble minPrice() {
        return comparable().mapToDouble(RankingEntry::priceIndex).min();
    }

    public OptionalDouble maxPrice() {
        return comparable().mapToDouble(RankingEntry::priceIndex).max();
    }

    public OptionalDouble minDistance() {
        return comparable().mapToDouble(RankingEntry::distanceMeters).min();
    }

    public OptionalDouble maxDistance() {
        return comparable().mapToDouble(RankingEntry::distanceMeters).max();
    }

    private Stream<RankingEntry> comparable() {
        return entries.stream()
                .filter(RankingEntry::hasPrice)
                .filter(entry -> !entry.candidate().temporarilyClosed());
    }

    private static List<RankingEntry> withFilter(List<RankingCandidate> candidates, String fuel) {
        return candidates.stream()
                .map(candidate -> {
                    BigDecimal price = candidate.availablePrices().get(fuel);

                    return price == null
                            ? new RankingEntry(candidate, null, 0, PriceInfo.MISSING)
                            : new RankingEntry(candidate, price.doubleValue(), 1, PriceInfo.COMPLETE);
                })
                .toList();
    }

    private static List<RankingEntry> withoutFilter(List<RankingCandidate> candidates) {
        // Media da regiao por combustivel, so com precos disponiveis.
        Map<String, double[]> sums = new HashMap<>();

        for (RankingCandidate candidate : candidates) {
            candidate.availablePrices().forEach((fuel, price) -> {
                double[] sum = sums.computeIfAbsent(fuel, key -> new double[2]);
                sum[0] += price.doubleValue();
                sum[1]++;
            });
        }

        Map<String, Double> averages = new HashMap<>();
        sums.forEach((fuel, sum) -> averages.put(fuel, sum[0] / sum[1]));

        return candidates.stream()
                .map(candidate -> {
                    Map<String, BigDecimal> prices = candidate.availablePrices();

                    if (prices.isEmpty()) {
                        return new RankingEntry(candidate, null, 0, PriceInfo.MISSING);
                    }

                    double index = prices.entrySet().stream()
                            .mapToDouble(price -> price.getValue().doubleValue() / averages.get(price.getKey()))
                            .average()
                            .orElseThrow();

                    double coverage = (double) prices.size() / averages.size();

                    return new RankingEntry(
                            candidate,
                            index,
                            coverage,
                            coverage < 1 ? PriceInfo.PARTIAL : PriceInfo.COMPLETE
                    );
                })
                .toList();
    }
}
