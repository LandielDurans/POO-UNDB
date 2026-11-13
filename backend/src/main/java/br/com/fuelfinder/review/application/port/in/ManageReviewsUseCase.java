package br.com.fuelfinder.review.application.port.in;

import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import java.util.UUID;

/**
 * Avaliacoes: publicacao imediata, edicao curta pelo
 * autor, exclusao pelo autor e remocao pelo ADMIN.
 */
public interface ManageReviewsUseCase {

    /**
     * @throws br.com.fuelfinder.review.application.exception.ReviewTooSoonException
     */
    Review publish(PublishReviewCommand command);

    Review edit(UUID reviewId, UUID editorId, ReviewScores scores, String comment);

    void delete(UUID reviewId, UUID actorId);

    void remove(UUID reviewId, UUID adminId, ModerationReason reason, String note);
}
