package br.com.fuelfinder.review.domain;

import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.enums.ReviewStatus;
import br.com.fuelfinder.review.domain.exception.InvalidReviewStateException;
import br.com.fuelfinder.review.domain.exception.ReviewEditWindowClosedException;
import br.com.fuelfinder.review.domain.exception.ReviewNotOwnedException;
import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReviewTest {

    private static final Instant NOW = Instant.parse("2026-11-12T12:00:00Z");
    private static final Duration WINDOW = Duration.ofMinutes(3);
    private static final UUID AUTHOR = UUID.randomUUID();

    @Test
    void shouldComputeOverallFromTheFourScores() {
        assertEquals(new BigDecimal("4.25"), new ReviewScores(5, 4, 5, 3).overall());
        assertEquals(new BigDecimal("1.00"), new ReviewScores(1, 1, 1, 1).overall());
        // 3,5 + 0,25 -> 3,75; arredondamento so na segunda casa.
        assertEquals(new BigDecimal("3.75"), new ReviewScores(4, 4, 4, 3).overall());

        assertThrows(IllegalArgumentException.class, () -> new ReviewScores(0, 4, 4, 4));
        assertThrows(IllegalArgumentException.class, () -> new ReviewScores(4, 6, 4, 4));
    }

    @Test
    void shouldLetOnlyTheAuthorEditWithinThreeMinutes() {
        Review review = published();
        ReviewScores better = new ReviewScores(5, 5, 5, 5);

        assertThrows(ReviewNotOwnedException.class,
                () -> review.edit(UUID.randomUUID(), better, null, NOW.plusSeconds(10), WINDOW));

        review.edit(AUTHOR, better, "  Muito   bom ", NOW.plus(WINDOW), WINDOW);

        assertEquals(new BigDecimal("5.00"), review.overall());
        assertEquals("Muito bom", review.getComment().orElseThrow());
        assertThrows(ReviewEditWindowClosedException.class,
                () -> review.edit(AUTHOR, better, null, NOW.plus(WINDOW).plusSeconds(1), WINDOW));
    }

    @Test
    void shouldLetTheAuthorDeleteAtAnyTime() {
        Review review = published();

        assertThrows(ReviewNotOwnedException.class, () -> review.deleteBy(UUID.randomUUID(), NOW));

        review.deleteBy(AUTHOR, NOW.plus(Duration.ofDays(30)));

        assertEquals(ReviewStatus.DELETED, review.getStatus());
        assertFalse(review.isEditableAt(NOW, WINDOW));
        assertThrows(InvalidReviewStateException.class, () -> review.deleteBy(AUTHOR, NOW));
    }

    @Test
    void shouldLetAdminRemoveWithAReason() {
        Review review = published();
        UUID admin = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class,
                () -> review.remove(admin, ModerationReason.OTHER, " ", NOW));

        review.remove(admin, ModerationReason.SPAM, null, NOW.plusSeconds(60));

        assertEquals(ReviewStatus.REMOVED, review.getStatus());
        assertEquals(admin, review.getRemoval().orElseThrow().by());
        assertThrows(InvalidReviewStateException.class,
                () -> review.remove(admin, ModerationReason.SPAM, null, NOW));
    }

    @Test
    void shouldLimitTheComment() {
        assertThrows(IllegalArgumentException.class, () -> Review.publish(
                UUID.randomUUID(), AUTHOR, new ReviewScores(3, 3, 3, 3), "x".repeat(501), NOW
        ));
        assertTrue(Review.publish(UUID.randomUUID(), AUTHOR, new ReviewScores(3, 3, 3, 3), "  ", NOW)
                .getComment().isEmpty());
    }

    private static Review published() {
        return Review.publish(UUID.randomUUID(), AUTHOR, new ReviewScores(4, 4, 4, 4), null, NOW);
    }
}
