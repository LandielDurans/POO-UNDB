package br.com.fuelfinder.fuel.application.model;

import br.com.fuelfinder.fuel.application.plausibility.ReferencePrice;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;
import br.com.fuelfinder.fuel.domain.valueobject.PricePerLiter;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Um preco publicado (2.19): combustivel, preco anterior
 * e novo, responsavel, data e o contexto da auditoria.
 *
 * @param previousPrice nulo no primeiro preco do combustivel
 * @param justification opcional (2.25)
 * @param reference     referencia de plausibilidade usada, se havia
 */
public record PriceChange(
        UUID stationId,
        FuelType fuel,
        PricePerLiter previousPrice,
        PricePerLiter newPrice,
        UUID changedBy,
        Instant changedAt,
        Justification justification,
        boolean outlierConfirmed,
        ReferencePrice reference
) {

    public PriceChange {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(newPrice, "Preco nao pode ser nulo.");
        Objects.requireNonNull(changedBy, "Responsavel nao pode ser nulo.");
        Objects.requireNonNull(changedAt, "Data nao pode ser nula.");

        if (outlierConfirmed && reference == null) {
            throw new IllegalArgumentException("Preco fora do padrao exige a referencia.");
        }
    }
}
