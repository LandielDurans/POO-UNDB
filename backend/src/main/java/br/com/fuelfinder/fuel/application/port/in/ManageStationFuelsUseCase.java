package br.com.fuelfinder.fuel.application.port.in;

import br.com.fuelfinder.fuel.application.model.FuelView;
import br.com.fuelfinder.fuel.application.model.PriceUpdate;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.valueobject.Justification;

import java.util.UUID;

/**
 * Operacoes do gerente sobre os combustiveis do proprio
 * posto (2.45): sem aprovacao do ADMIN, mas auditadas.
 */
public interface ManageStationFuelsUseCase {

    /**
     * @throws br.com.fuelfinder.fuel.application.exception.PriceOutOfRangeException
     *         se o preco estiver fora da faixa e nao houver confirmacao
     */
    PriceUpdate publishPrice(PublishPriceCommand command);

    FuelView markUnavailable(UUID stationId, FuelType fuel, Justification reason, UUID actorId);

    FuelView reactivate(UUID stationId, FuelType fuel, UUID actorId);
}
