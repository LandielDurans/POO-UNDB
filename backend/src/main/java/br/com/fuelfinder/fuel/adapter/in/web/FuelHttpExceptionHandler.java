package br.com.fuelfinder.fuel.adapter.in.web;

import br.com.fuelfinder.fuel.application.exception.FuelNotOfferedException;
import br.com.fuelfinder.fuel.application.exception.FuelStationNotFoundException;
import br.com.fuelfinder.fuel.application.exception.FuelUnavailableException;
import br.com.fuelfinder.fuel.application.exception.PriceOutOfRangeException;
import br.com.fuelfinder.fuel.application.exception.StationFuelModifiedException;
import br.com.fuelfinder.fuel.application.plausibility.PlausibilityCheck;
import br.com.fuelfinder.fuel.domain.exception.InvalidFuelStateException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Erros do modulo de combustiveis, com "code" estavel.
 * Dados invalidos (IllegalArgumentException) seguem o
 * tratamento global: 400.
 */
@RestControllerAdvice
public class FuelHttpExceptionHandler {

    @ExceptionHandler(FuelStationNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleStationNotFound(FuelStationNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Posto nao encontrado", exception.getMessage(), "STATION_NOT_FOUND");
    }

    @ExceptionHandler(FuelNotOfferedException.class)
    public ResponseEntity<ProblemDetail> handleNotOffered(FuelNotOfferedException exception) {
        return problem(HttpStatus.NOT_FOUND, "Combustivel sem preco", exception.getMessage(), "FUEL_NOT_OFFERED");
    }

    @ExceptionHandler(FuelUnavailableException.class)
    public ResponseEntity<ProblemDetail> handleUnavailable(FuelUnavailableException exception) {
        return problem(HttpStatus.CONFLICT, "Combustivel indisponivel", exception.getMessage(), "FUEL_UNAVAILABLE");
    }

    @ExceptionHandler(InvalidFuelStateException.class)
    public ResponseEntity<ProblemDetail> handleInvalidState(InvalidFuelStateException exception) {
        return problem(HttpStatus.CONFLICT, "Operacao nao permitida", exception.getMessage(), "INVALID_FUEL_STATE");
    }

    @ExceptionHandler(StationFuelModifiedException.class)
    public ResponseEntity<ProblemDetail> handleModified(StationFuelModifiedException exception) {
        return problem(HttpStatus.CONFLICT, "Alteracao concorrente", exception.getMessage(), "PRICE_MODIFIED");
    }

    /**
     * 2.23: informa que o valor esta fora do padrao, com a
     * referencia, e pede confirmacao explicita.
     */
    @ExceptionHandler(PriceOutOfRangeException.class)
    public ResponseEntity<ProblemDetail> handleOutOfRange(PriceOutOfRangeException exception) {
        PlausibilityCheck check = exception.check();

        ResponseEntity<ProblemDetail> response = problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "Preco fora do padrao",
                exception.getMessage(),
                "PRICE_OUT_OF_RANGE"
        );

        ProblemDetail problem = response.getBody();
        problem.setProperty("reference", check.reference().value());
        problem.setProperty("referenceSource", check.reference().source().name());
        problem.setProperty("deviationPercent", check.deviationPercent().orElseThrow());
        problem.setProperty(
                "maxDeviationPercent",
                exception.maxDeviation().multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
        );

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
