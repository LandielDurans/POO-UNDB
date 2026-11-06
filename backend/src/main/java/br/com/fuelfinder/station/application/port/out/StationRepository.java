package br.com.fuelfinder.station.application.port.out;

import br.com.fuelfinder.station.application.model.StationAuditEntry;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.util.List;
import java.util.Optional;

public interface StationRepository {

    /**
     * Grava o posto novo e sua auditoria na mesma transacao.
     *
     * @throws br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException
     *         se outro posto ativo usar o mesmo CNPJ
     */
    void insert(Station station, StationAuditEntry audit);

    /**
     * Grava as alteracoes e a auditoria na mesma transacao,
     * desde que ninguem tenha alterado o posto desde a
     * leitura (versao).
     *
     * @throws br.com.fuelfinder.station.application.exception.StationConcurrentModificationException
     * @throws br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException
     */
    void update(Station station, StationAuditEntry audit);

    Optional<Station> findById(StationId id);

    /**
     * @param excluding posto ignorado na checagem (o proprio, na alteracao)
     */
    boolean existsActiveWithCnpj(Cnpj cnpj, StationId excluding);

    List<Station> search(String text, boolean includeInactive, int offset, int limit);

    long count(String text, boolean includeInactive);

    List<StationDistance> findNearby(GeoPoint origin, double radiusMeters, int limit);

    List<StationId> findActiveIdsInCity(String city, String state);

    /**
     * Auditoria do posto, da mais recente para a mais antiga.
     */
    List<StationAuditEntry> findAudit(StationId id, int offset, int limit);

    record StationDistance(Station station, double distanceMeters) {
    }
}
