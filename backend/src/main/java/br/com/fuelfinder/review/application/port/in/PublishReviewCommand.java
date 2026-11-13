package br.com.fuelfinder.review.application.port.in;

import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import java.util.Objects;
import java.util.UUID;

public record PublishReviewCommand(UUID stationId, UUID authorId, ReviewScores scores, String comment) {

    public PublishReviewCommand {
        Objects.requireNonNull(stationId, "Posto nao pode ser nulo.");
        Objects.requireNonNull(authorId, "Autor nao pode ser nulo.");
        Objects.requireNonNull(scores, "Notas nao podem ser nulas.");
    }
}
