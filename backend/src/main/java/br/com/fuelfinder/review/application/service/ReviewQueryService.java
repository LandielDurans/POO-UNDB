package br.com.fuelfinder.review.application.service;

import br.com.fuelfinder.review.application.exception.ReviewStationNotFoundException;
import br.com.fuelfinder.review.application.model.RatingSummary;
import br.com.fuelfinder.review.application.model.ReviewPage;
import br.com.fuelfinder.review.application.port.in.QueryReviewsUseCase;
import br.com.fuelfinder.review.application.port.out.ReviewRepository;
import br.com.fuelfinder.review.application.port.out.ReviewStations;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class ReviewQueryService implements QueryReviewsUseCase {

    private final ReviewRepository repository;
    private final ReviewStations stations;
    private final Duration editWindow;

    public ReviewQueryService(ReviewRepository repository, ReviewStations stations, Duration editWindow) {
        this.repository = Objects.requireNonNull(repository);
        this.stations = Objects.requireNonNull(stations);
        this.editWindow = Objects.requireNonNull(editWindow);
    }

    @Override
    public ReviewPage list(UUID stationId, int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Pagina nao pode ser negativa.");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Tamanho da pagina deve estar entre 1 e " + MAX_PAGE_SIZE + "."
            );
        }

        requireActiveStation(stationId);

        return new ReviewPage(
                repository.findActive(stationId, page * size, size),
                page,
                size,
                repository.countActive(stationId)
        );
    }

    @Override
    public RatingSummary summary(UUID stationId) {
        requireActiveStation(stationId);

        return repository.summary(stationId);
    }

    @Override
    public Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds) {
        Objects.requireNonNull(stationIds, "Postos nao podem ser nulos.");

        return stationIds.isEmpty() ? Map.of() : repository.averagesOf(stationIds);
    }

    @Override
    public Duration editWindow() {
        return editWindow;
    }

    private void requireActiveStation(UUID stationId) {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");

        if (!stations.isActive(stationId)) {
            throw new ReviewStationNotFoundException();
        }
    }
}
