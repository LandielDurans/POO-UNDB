package br.com.fuelfinder.ranking.application.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Preco atual de um combustivel num posto. stale
 * (sem atualizacao ha 15 dias) e so informativo: nao
 * penaliza no ranking (2.33).
 */
public record PriceTag(String fuel, BigDecimal price, boolean stale, boolean available) {

    public PriceTag {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(price, "Preco nao pode ser nulo.");
    }
}
