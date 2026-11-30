package br.com.fuelfinder.review.adapter.in.web;

import br.com.fuelfinder.review.application.exception.ReviewModifiedException;
import br.com.fuelfinder.review.application.exception.ReviewNotFoundException;
import br.com.fuelfinder.review.application.exception.ReviewStationNotFoundException;
import br.com.fuelfinder.review.application.exception.ReviewTooSoonException;
import br.com.fuelfinder.review.domain.exception.InvalidReviewStateException;
import br.com.fuelfinder.review.domain.exception.ReviewEditWindowClosedException;
import br.com.fuelfinder.review.domain.exception.ReviewNotOwnedException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Erros do modulo de avaliacoes, com "code" estavel.
 */
@RestControllerAdvice
public class ReviewHttpExceptionHandler {

    @ExceptionHandler(ReviewNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(ReviewNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Avaliacao nao encontrada", exception.getMessage(), "REVIEW_NOT_FOUND");
    }

    @ExceptionHandler(ReviewStationNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleStation(ReviewStationNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Posto nao encontrado", exception.getMessage(), "STATION_NOT_FOUND");
    }

    @ExceptionHandler(ReviewNotOwnedException.class)
    public ResponseEntity<ProblemDetail> handleNotOwned(ReviewNotOwnedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Avaliacao de outro usuario", exception.getMessage(), "REVIEW_NOT_OWNED");
    }

    @ExceptionHandler(ReviewEditWindowClosedException.class)
    public ResponseEntity<ProblemDetail> handleWindow(ReviewEditWindowClosedException exception) {
        return problem(HttpStatus.CONFLICT, "Prazo de edicao encerrado", exception.getMessage(), "REVIEW_EDIT_WINDOW_CLOSED");
    }

    @ExceptionHandler(InvalidReviewStateException.class)
    public ResponseEntity<ProblemDetail> handleState(InvalidReviewStateException exception) {
        return problem(HttpStatus.CONFLICT, "Operacao nao permitida", exception.getMessage(), "INVALID_REVIEW_STATE");
    }

    @ExceptionHandler(ReviewModifiedException.class)
    public ResponseEntity<ProblemDetail> handleModified(ReviewModifiedException exception) {
        return problem(HttpStatus.CONFLICT, "Alteracao concorrente", exception.getMessage(), "REVIEW_MODIFIED");
    }

    @ExceptionHandler(ReviewTooSoonException.class)
    public ResponseEntity<ProblemDetail> handleTooSoon(ReviewTooSoonException exception) {
        ResponseEntity<ProblemDetail> response = problem(
                HttpStatus.CONFLICT,
                "Avaliacao recente",
                exception.getMessage(),
                "REVIEW_TOO_SOON"
        );

        response.getBody().setProperty("nextAllowedAt", exception.nextAllowedAt().toString());

        return response;
    }

    private static ResponseEntity<ProblemDetail> problem(
            HttpStatus status,
            String title,
            String detail,
            String code
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);

        return ResponseEntity.status(status).body(problem);
    }
}
