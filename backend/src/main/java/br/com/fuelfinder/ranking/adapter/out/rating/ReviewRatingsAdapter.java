package br.com.fuelfinder.ranking.adapter.out.rating;

import br.com.fuelfinder.ranking.application.port.out.StationRatings;
import br.com.fuelfinder.review.application.port.in.QueryReviewsUseCase;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Ponte para o modulo de avaliacoes: nota geral media
 * das avaliacoes ativas de cada posto.
 */
public final class ReviewRatingsAdapter implements StationRatings {

    private final QueryReviewsUseCase reviews;

    public ReviewRatingsAdapter(QueryReviewsUseCase reviews) {
        this.reviews = Objects.requireNonNull(reviews);
    }

    @Override
    public Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds) {
        return reviews.averagesOf(stationIds);
    }
}
