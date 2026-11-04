package br.com.fuelfinder.station.adapter.in.web;

import br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException;
import br.com.fuelfinder.station.application.exception.StationConcurrentModificationException;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.domain.exception.InvalidStationStateException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Erros do modulo de postos, com "code" estavel para
 * o cliente. Dados invalidos (IllegalArgumentException)
 * seguem o tratamento global: 400.
 */
@RestControllerAdvice
public class StationHttpExceptionHandler {

    @ExceptionHandler(StationNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(StationNotFoundException exception) {
        return problem(
                HttpStatus.NOT_FOUND,
                "Posto nao encontrado",
                "Posto nao encontrado ou inativo.",
                "STATION_NOT_FOUND"
        );
    }

    @ExceptionHandler(CnpjAlreadyRegisteredException.class)
    public ResponseEntity<ProblemDetail> handleDuplicateCnpj(
            CnpjAlreadyRegisteredException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "CNPJ ja cadastrado",
                exception.getMessage(),
                "CNPJ_ALREADY_REGISTERED"
        );
    }

    @ExceptionHandler(StationConcurrentModificationException.class)
    public ResponseEntity<ProblemDetail> handleConcurrentChange(
            StationConcurrentModificationException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Alteracao concorrente",
                exception.getMessage(),
                "STATION_MODIFIED"
        );
    }

    @ExceptionHandler(InvalidStationStateException.class)
    public ResponseEntity<ProblemDetail> handleInvalidState(
            InvalidStationStateException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Operacao nao permitida",
                exception.getMessage(),
                "INVALID_STATION_STATE"
        );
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
