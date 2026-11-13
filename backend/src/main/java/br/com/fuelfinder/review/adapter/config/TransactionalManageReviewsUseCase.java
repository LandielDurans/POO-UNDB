package br.com.fuelfinder.review.adapter.config;

import br.com.fuelfinder.review.application.port.in.ManageReviewsUseCase;
import br.com.fuelfinder.review.application.port.in.PublishReviewCommand;
import br.com.fuelfinder.review.domain.enums.ModerationReason;
import br.com.fuelfinder.review.domain.model.Review;
import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.UUID;

/**
 * Uma transacao por operacao: a trava por autor e posto
 * e a remocao com sua auditoria valem juntas.
 */
final class TransactionalManageReviewsUseCase implements ManageReviewsUseCase {

    private final ManageReviewsUseCase delegate;
    private final TransactionTemplate transaction;

    TransactionalManageReviewsUseCase(ManageReviewsUseCase delegate, TransactionTemplate transaction) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
    }

    @Override
    public Review publish(PublishReviewCommand command) {
        return transaction.execute(status -> delegate.publish(command));
    }

    @Override
    public Review edit(UUID reviewId, UUID editorId, ReviewScores scores, String comment) {
        return transaction.execute(status -> delegate.edit(reviewId, editorId, scores, comment));
    }

    @Override
    public void delete(UUID reviewId, UUID actorId) {
        transaction.executeWithoutResult(status -> delegate.delete(reviewId, actorId));
    }

    @Override
    public void remove(UUID reviewId, UUID adminId, ModerationReason reason, String note) {
        transaction.executeWithoutResult(status -> delegate.remove(reviewId, adminId, reason, note));
    }
}
