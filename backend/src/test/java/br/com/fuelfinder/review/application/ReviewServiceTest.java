package br.com.fuelfinder.review.application;

import br.com.fuelfinder.review.application.exception.ReviewStationNotFoundException;
import br.com.fuelfinder.review.application.exception.ReviewTooSoonException;
import br.com.fuelfinder.review.application.model.ModerationEvent;
import br.com.fuelfinder.review.application.port.in.PublishReviewCommand;
import br.com.fuelfinder.review.application.port.out.ReviewRepository;
import br.com.fuelfinder.review.application.port.out.ReviewStations;
import br.com.fuelfinder.review.application.service.ReviewService;
import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReviewServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-12T12:00:00Z");
    private static final Duration WEEK = Duration.ofDays(7);
    private static final UUID STATION = UUID.randomUUID();
    private static final UUID AUTHOR = UUID.randomUUID();

    private ReviewRepository repository;
    private ReviewStations stations;
    private ReviewService service;

    @BeforeEach
    void setUp() {
        repository = mock(ReviewRepository.class);
        stations = mock(ReviewStations.class);
        when(stations.isActive(STATION)).thenReturn(true);
        when(repository.lastReviewAt(AUTHOR, STATION)).thenReturn(Optional.empty());

        service = new ReviewService(
                repository, stations, WEEK, Duration.ofMinutes(3), Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void shouldPublishAfterLockingAuthorAndStation() {
        Review review = service.publish(command());

        assertEquals(NOW, review.getCreatedAt());

        // A trava vem antes da checagem do intervalo.
        InOrder order = inOrder(repository);
        order.verify(repository).lockAuthorStation(AUTHOR, STATION);
        order.verify(repository).lastReviewAt(AUTHOR, STATION);
        order.verify(repository).insert(review);
    }

    @Test
    void shouldRequireSevenDaysBetweenReviewsOfTheSameStation() {
        Instant last = NOW.minus(WEEK).plusSeconds(1);
        when(repository.lastReviewAt(AUTHOR, STATION)).thenReturn(Optional.of(last));

        ReviewTooSoonException tooSoon = assertThrows(ReviewTooSoonException.class, () -> service.publish(command()));
        assertEquals(last.plus(WEEK), tooSoon.nextAllowedAt());
        verify(repository, never()).insert(any());

        when(repository.lastReviewAt(AUTHOR, STATION)).thenReturn(Optional.of(NOW.minus(WEEK)));
        assertNotNull(service.publish(command()));
    }

    @Test
    void shouldRejectInactiveStations() {
        when(stations.isActive(STATION)).thenReturn(false);

        assertThrows(ReviewStationNotFoundException.class, () -> service.publish(command()));
        verify(repository, never()).lockAuthorStation(any(), any());
    }

    @Test
    void shouldAuditModeration() {
        Review review = Review.publish(STATION, AUTHOR, new ReviewScores(1, 1, 1, 1), "spam", NOW.minusSeconds(60));
        UUID admin = UUID.randomUUID();
        when(repository.findById(review.getId())).thenReturn(Optional.of(review));

        service.remove(review.getId(), admin, ModerationReason.SPAM, null);

        verify(repository).update(review);
        ArgumentCaptor<ModerationEvent> event = ArgumentCaptor.forClass(ModerationEvent.class);
        verify(repository).recordModeration(event.capture());
        assertEquals(admin, event.getValue().actorId());
        assertEquals(ModerationReason.SPAM, event.getValue().reason());
    }

    private static PublishReviewCommand command() {
        return new PublishReviewCommand(STATION, AUTHOR, new ReviewScores(5, 4, 5, 3), "Bom atendimento");
    }
}
