package br.com.fuelfinder.station.domain.model;

import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.enums.OperatingStatus;
import br.com.fuelfinder.station.domain.enums.StationStatus;
import br.com.fuelfinder.station.domain.exception.InvalidStationStateException;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Unidade (posto) cadastrada no FuelFinder.
 *
 * Dados estruturais (nome, CNPJ, endereco, posicao,
 * horario) so mudam por um ADMIN. O fechamento
 * temporario e operacional e nao altera o cadastro.
 */
public final class Station {

    private static final int MAX_NAME_LENGTH = 120;
    private static final int MAX_BRAND_LENGTH = 60;
    private static final int MAX_REASON_LENGTH = 200;
    private static final int MAX_NOTE_LENGTH = 300;

    private final StationId id;
    private final Instant createdAt;

    private String name;
    private Cnpj cnpj;
    private String brand;
    private StationAddress address;
    private GeoPoint location;
    private OpeningHours openingHours;
    private StationStatus status;
    private TemporaryClosure temporaryClosure;
    private Inactivation inactivation;
    private Instant updatedAt;
    private long version;

    private Station(
            StationId id,
            String name,
            Cnpj cnpj,
            String brand,
            StationAddress address,
            GeoPoint location,
            OpeningHours openingHours,
            StationStatus status,
            TemporaryClosure temporaryClosure,
            Inactivation inactivation,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "Id nao pode ser nulo.");
        this.name = validateName(name);
        this.cnpj = Objects.requireNonNull(cnpj, "CNPJ nao pode ser nulo.");
        this.brand = normalizeBrand(brand);
        this.address = Objects.requireNonNull(address, "Endereco nao pode ser nulo.");
        this.location = Objects.requireNonNull(location, "Localizacao nao pode ser nula.");
        this.openingHours = Objects.requireNonNull(
                openingHours, "Horario nao pode ser nulo."
        );
        this.status = Objects.requireNonNull(status, "Status nao pode ser nulo.");
        this.temporaryClosure = temporaryClosure;
        this.inactivation = inactivation;
        this.createdAt = Objects.requireNonNull(createdAt, "Criacao nao pode ser nula.");
        this.updatedAt = Objects.requireNonNull(updatedAt, "Atualizacao nao pode ser nula.");
        this.version = version;

        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException(
                    "Atualizacao nao pode ser anterior a criacao."
            );
        }

        if ((status == StationStatus.INACTIVE) != (inactivation != null)) {
            throw new IllegalArgumentException(
                    "Posto inativo deve ter dados de inativacao, e so ele."
            );
        }

        if (status == StationStatus.INACTIVE && temporaryClosure != null) {
            throw new IllegalArgumentException(
                    "Posto inativo nao tem fechamento temporario."
            );
        }
    }

    public static Station register(
            StationId id,
            String name,
            Cnpj cnpj,
            String brand,
            StationAddress address,
            GeoPoint location,
            OpeningHours openingHours,
            Instant registeredAt
    ) {
        return new Station(
                id, name, cnpj, brand, address, location, openingHours,
                StationStatus.ACTIVE, null, null,
                registeredAt, registeredAt, 0
        );
    }

    public static Station reconstitute(
            StationId id,
            String name,
            Cnpj cnpj,
            String brand,
            StationAddress address,
            GeoPoint location,
            OpeningHours openingHours,
            StationStatus status,
            TemporaryClosure temporaryClosure,
            Inactivation inactivation,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        return new Station(
                id, name, cnpj, brand, address, location, openingHours,
                status, temporaryClosure, inactivation,
                createdAt, updatedAt, version
        );
    }

    public void updateDetails(
            String name,
            Cnpj cnpj,
            String brand,
            StationAddress address,
            GeoPoint location,
            OpeningHours openingHours,
            Instant changedAt
    ) {
        requireActive();
        validateChangeTime(changedAt);

        this.name = validateName(name);
        this.cnpj = Objects.requireNonNull(cnpj, "CNPJ nao pode ser nulo.");
        this.brand = normalizeBrand(brand);
        this.address = Objects.requireNonNull(address, "Endereco nao pode ser nulo.");
        this.location = Objects.requireNonNull(location, "Localizacao nao pode ser nula.");
        this.openingHours = Objects.requireNonNull(
                openingHours, "Horario nao pode ser nulo."
        );
        this.updatedAt = changedAt;
    }

    public void closeTemporarily(String reason, Instant closedAt) {
        requireActive();
        validateChangeTime(closedAt);

        if (temporaryClosure != null) {
            throw new InvalidStationStateException(
                    "Posto ja esta fechado temporariamente."
            );
        }

        this.temporaryClosure = new TemporaryClosure(
                closedAt,
                requireText(reason, "Motivo do fechamento", MAX_REASON_LENGTH)
        );
        this.updatedAt = closedAt;
    }

    public void reopen(Instant reopenedAt) {
        requireActive();
        validateChangeTime(reopenedAt);

        if (temporaryClosure == null) {
            throw new InvalidStationStateException(
                    "Posto nao esta fechado temporariamente."
            );
        }

        this.temporaryClosure = null;
        this.updatedAt = reopenedAt;
    }

    public void inactivate(
            InactivationReason reason,
            String note,
            Instant inactivatedAt
    ) {
        requireActive();
        validateChangeTime(inactivatedAt);
        Objects.requireNonNull(reason, "Motivo da inativacao e obrigatorio.");

        String normalizedNote = note == null || note.isBlank()
                ? null
                : requireText(note, "Observacao", MAX_NOTE_LENGTH);

        if (reason == InactivationReason.OTHER && normalizedNote == null) {
            throw new IllegalArgumentException(
                    "Motivo OTHER exige uma observacao."
            );
        }

        this.status = StationStatus.INACTIVE;
        this.temporaryClosure = null;
        this.inactivation = new Inactivation(inactivatedAt, reason, normalizedNote);
        this.updatedAt = inactivatedAt;
    }

    /**
     * @param localTime horario local da unidade
     */
    public OperatingStatus operatingStatusAt(LocalTime localTime) {
        if (temporaryClosure != null) {
            return OperatingStatus.TEMPORARILY_CLOSED;
        }

        return openingHours.isOpenAt(localTime)
                ? OperatingStatus.OPEN
                : OperatingStatus.CLOSED;
    }

    public boolean isActive() {
        return status == StationStatus.ACTIVE;
    }

    private void requireActive() {
        if (status != StationStatus.ACTIVE) {
            throw new InvalidStationStateException(
                    "Operacao permitida apenas para posto ativo."
            );
        }
    }

    private void validateChangeTime(Instant changedAt) {
        Objects.requireNonNull(changedAt, "Data da alteracao nao pode ser nula.");

        if (changedAt.isBefore(updatedAt)) {
            throw new IllegalArgumentException(
                    "Alteracao nao pode ser anterior a ultima atualizacao."
            );
        }
    }

    private static String validateName(String name) {
        String normalized = requireText(name, "Nome", MAX_NAME_LENGTH);

        if (normalized.length() < 2) {
            throw new IllegalArgumentException(
                    "Nome deve ter ao menos 2 caracteres."
            );
        }

        return normalized;
    }

    private static String normalizeBrand(String brand) {
        if (brand == null || brand.isBlank()) {
            return null;
        }

        return requireText(brand, "Bandeira", MAX_BRAND_LENGTH);
    }

    private static String requireText(String value, String field, int maxLength) {
        Objects.requireNonNull(value, field + " nao pode ser nulo.");

        String normalized = value.trim().replaceAll("\\s+", " ");

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(field + " nao pode ser vazio.");
        }

        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " deve ter no maximo " + maxLength + " caracteres."
            );
        }

        return normalized;
    }

    public StationId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Cnpj getCnpj() {
        return cnpj;
    }

    /** Vazio quando o posto e bandeira branca. */
    public Optional<String> getBrand() {
        return Optional.ofNullable(brand);
    }

    public StationAddress getAddress() {
        return address;
    }

    public GeoPoint getLocation() {
        return location;
    }

    public OpeningHours getOpeningHours() {
        return openingHours;
    }

    public StationStatus getStatus() {
        return status;
    }

    public Optional<TemporaryClosure> getTemporaryClosure() {
        return Optional.ofNullable(temporaryClosure);
    }

    public Optional<Inactivation> getInactivation() {
        return Optional.ofNullable(inactivation);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** Versao lida do banco, para controle de concorrencia otimista. */
    public long getVersion() {
        return version;
    }

    public record TemporaryClosure(Instant since, String reason) {

        public TemporaryClosure {
            Objects.requireNonNull(since, "Inicio do fechamento nao pode ser nulo.");
            Objects.requireNonNull(reason, "Motivo do fechamento nao pode ser nulo.");
        }
    }

    public record Inactivation(
            Instant at,
            InactivationReason reason,
            String note
    ) {

        public Inactivation {
            Objects.requireNonNull(at, "Data da inativacao nao pode ser nula.");
            Objects.requireNonNull(reason, "Motivo da inativacao nao pode ser nulo.");
        }
    }
}
