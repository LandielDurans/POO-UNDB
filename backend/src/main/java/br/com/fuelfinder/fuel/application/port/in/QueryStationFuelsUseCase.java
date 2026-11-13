package br.com.fuelfinder.fuel.application.port.in;

import br.com.fuelfinder.fuel.application.model.FuelAuditEntry;
import br.com.fuelfinder.fuel.application.model.FuelEstimate;
import br.com.fuelfinder.fuel.application.model.FuelView;
import br.com.fuelfinder.fuel.application.model.PriceChange;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Leituras publicas dos combustiveis de um posto ativo.
 */
public interface QueryStationFuelsUseCase {

    int MAX_HISTORY_DAYS = 365;
    int MAX_AUDIT_PAGE_SIZE = 100;

    /**
     * O "cardapio" (2.15): combustiveis com preco, na
     * ordem de FuelType.
     */
    List<FuelView> menu(UUID stationId);

    /**
     * Combustiveis de varios postos de uma vez (ex.: o
     * ranking). Nao confere se os postos estao ativos:
     * quem chama ja os escolheu.
     */
    Map<UUID, List<FuelView>> currentFuels(Collection<UUID> stationIds);

    /**
     * Precos publicados nos ultimos days dias (2.20).
     */
    List<PriceChange> history(UUID stationId, FuelType fuel, int days);

    /**
     * Litros aproximados para o valor (2.30).
     *
     * @throws br.com.fuelfinder.fuel.application.exception.FuelUnavailableException
     */
    FuelEstimate estimate(UUID stationId, FuelType fuel, BigDecimal amount);

    /**
     * Auditoria dos combustiveis (2.55): precos fora do
     * padrao e disponibilidade. Os precos publicados ficam
     * no historico.
     */
    List<FuelAuditEntry> audit(UUID stationId, int page, int size);
}
