package br.com.fuelfinder.review.application.service;

import br.com.fuelfinder.review.application.exception.ReviewNotFoundException;
import br.com.fuelfinder.review.application.exception.ReviewStationNotFoundException;
import br.com.fuelfinder.review.application.exception.ReviewTooSoonException;
import br.com.fuelfinder.review.application.model.ModerationEvent;
import br.com.fuelfinder.review.application.port.in.ManageReviewsUseCase;
import br.com.fuelfinder.review.application.port.in.PublishReviewCommand;
import br.com.fuelfinder.review.application.port.out.ReviewRepository;
import br.com.fuelfinder.review.application.port.out.ReviewStations;
import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Precisa rodar dentro de uma transacao (ver
 * ReviewConfiguration): a trava por autor e posto vale
 * ate o fim dela.
 */
public final class ReviewService implements ManageReviewsUseCase {

    private final ReviewRepository repository;
    private final ReviewStations stations;
    private final Duration minInterval;
    private final Duration editWindow;
    private final Clock clock;

    public ReviewService(
            ReviewRepository repository,
            ReviewStations stations,
            Duration minInterval,
            Duration editWindow,
            Clock clock
    ) {
        this.repository = Objects.requireNonNull(repository);
        this.stations = Objects.requireNonNull(stations);
        this.minInterval = Objects.requireNonNull(minInterval);
        this.editWindow = Objects.requireNonNull(editWindow);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Review publish(PublishReviewCommand command) {
        Objects.requireNonNull(command, "Comando nao pode ser nulo.");

        if (!stations.isActive(command.stationId())) {
            throw new ReviewStationNotFoundException();
        }

        repository.lockAuthorStation(command.authorId(), command.stationId());

        Instant now = clock.instant();
        Optional<Instant> last = repository.lastReviewAt(command.authorId(), command.stationId());

        // Nova avaliacao do mesmo posto so depois do intervalo (2.34).
        if (last.isPresent() && now.isBefore(last.get().plus(minInterval))) {
            throw new ReviewTooSoonException(last.get().plus(minInterval));
        }

        Review review = Review.publish(
                command.stationId(),
                command.authorId(),
                command.scores(),
                command.comment(),
                now
        );

        repository.insert(review);

        return review;
    }

    @Override
    public Review edit(UUID reviewId, UUID editorId, ReviewScores scores, String comment) {
        Review review = load(reviewId);

        review.edit(editorId, scores, comment, clock.instant(), editWindow);
        repository.update(review);

        return review;
    }

    @Override
    public void delete(UUID reviewId, UUID actorId) {
        Review review = load(reviewId);

        review.deleteBy(actorId, clock.instant());
        repository.update(review);
    }

    @Override
    public void remove(UUID reviewId, UUID adminId, ModerationReason reason, String note) {
        Review review = load(reviewId);
        Instant now = clock.instant();

        review.remove(adminId, reason, note, now);
        repository.update(review);

        Review.Removal removal = review.getRemoval().orElseThrow();
        repository.recordModeration(new ModerationEvent(
                review.getId(),
                "REMOVED",
                adminId,
                removal.reason(),
                removal.note(),
                removal.at()
        ));
    }

    private Review load(UUID reviewId) {
        Objects.requireNonNull(reviewId, "Avaliacao nao pode ser nula.");

        return repository.findById(reviewId)
                .orElseThrow(ReviewNotFoundException::new);
    }
}
