package br.com.fuelfinder.review.application.port.out;

import br.com.fuelfinder.review.application.model.ModerationEvent;
import br.com.fuelfinder.review.application.model.RatingSummary;
import br.com.fuelfinder.review.domain.model.Review;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository {

    /**
     * Serializa, ate o fim da transacao, as avaliacoes do
     * mesmo autor no mesmo posto: duas publicacoes ao mesmo
     * tempo nao furam o intervalo minimo.
     */
    void lockAuthorStation(UUID authorId, UUID stationId);

    /**
     * Data da avaliacao mais recente do autor no posto,
     * em qualquer status: excluir nao reabre o intervalo.
     */
    Optional<Instant> lastReviewAt(UUID authorId, UUID stationId);

    void insert(Review review);

    /**
     * @throws br.com.fuelfinder.review.application.exception.ReviewModifiedException
     */
    void update(Review review);

    void recordModeration(ModerationEvent event);

    Optional<Review> findById(UUID id);

    List<Review> findActive(UUID stationId, int offset, int limit);

    long countActive(UUID stationId);

    RatingSummary summary(UUID stationId);

    Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds);
}
