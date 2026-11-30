package br.com.fuelfinder.fuel.application.port.out;

import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.application.model.PriceChange;
import br.com.fuelfinder.fuel.domain.enums.FuelType;
import br.com.fuelfinder.fuel.domain.model.StationFuel;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StationFuelRepository {

    Optional<StationFuel> find(UUID stationId, FuelType fuel);

    List<StationFuel> findAll(UUID stationId);

    List<StationFuel> findAllByStations(Collection<UUID> stationIds);

    /**
     * Grava o preco, o historico e, se houver, a auditoria
     * na mesma transacao. O combustivel e criado no
     * primeiro preco.
     *
     * @throws br.com.fuelfinder.fuel.application.exception.StationFuelModifiedException
     *         se outra operacao alterou o combustivel desde a leitura
     */
    void savePrice(StationFuel fuel, PriceChange change, FuelAuditEntry audit);

    /**
     * @throws br.com.fuelfinder.fuel.application.exception.StationFuelModifiedException
     */
    void saveAvailability(StationFuel fuel, FuelAuditEntry audit);

    void audit(FuelAuditEntry entry);

    /**
     * Auditoria dos combustiveis do posto, da mais recente
     * para a mais antiga.
     */
    List<FuelAuditEntry> findAudit(UUID stationId, int offset, int limit);

    /**
     * Precos publicados desde since, do mais antigo ao
     * mais recente.
     */
    List<PriceChange> history(UUID stationId, FuelType fuel, Instant since);
}
