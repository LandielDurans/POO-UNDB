package br.com.fuelfinder.review.application.port.in;

import br.com.fuelfinder.review.application.model.RatingSummary;
import br.com.fuelfinder.review.application.model.ReviewPage;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

public interface QueryReviewsUseCase {

    int MAX_PAGE_SIZE = 50;

    /**
     * Avaliacoes ativas de um posto ativo, da mais recente
     * para a mais antiga.
     */
    ReviewPage list(UUID stationId, int page, int size);

    RatingSummary summary(UUID stationId);

    /**
     * Nota geral media por posto; postos sem avaliacao
     * ficam de fora.
     */
    Map<UUID, BigDecimal> averagesOf(Collection<UUID> stationIds);

    /**
     * Prazo de edicao, para a resposta indicar se a
     * avaliacao ainda pode ser editada.
     */
    Duration editWindow();
}
