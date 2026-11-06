package br.com.fuelfinder.fuel.application.port.in;

import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.enums.OperationalReason;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * @param confirmOutlier confirmacao explicita de um preco
 *                       fora da faixa (2.23)
 * @param justification  opcional (2.25)
 */
public record PublishPriceCommand(
        UUID stationId,
        FuelType fuel,
        BigDecimal price,
        boolean confirmOutlier,
        OperationalReason justification,
        String justificationNote,
        UUID actorId
) {

    public PublishPriceCommand {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(price, "Preco nao pode ser nulo.");
        Objects.requireNonNull(actorId, "Ator nao pode ser nulo.");
    }
}
