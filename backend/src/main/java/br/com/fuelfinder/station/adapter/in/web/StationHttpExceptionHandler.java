package br.com.fuelfinder.station.adapter.in.web;

import br.com.fuelfinder.station.application.exception.CnpjAlreadyRegisteredException;
import br.com.fuelfinder.station.application.exception.IneligibleManagerAccountException;
import br.com.fuelfinder.station.application.exception.NotAStationManagerException;
import br.com.fuelfinder.station.application.exception.StationConcurrentModificationException;
import br.com.fuelfinder.station.application.exception.StationHasNoManagerException;
import br.com.fuelfinder.station.application.exception.StationNotFoundException;
import br.com.fuelfinder.station.application.exception.UnknownManagerAccountException;
import br.com.fuelfinder.station.application.exception.UserAlreadyManagesStationException;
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

    @ExceptionHandler(UnknownManagerAccountException.class)
    public ResponseEntity<ProblemDetail> handleUnknownAccount(
            UnknownManagerAccountException exception
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "Conta nao encontrada",
                exception.getMessage(),
                "USER_NOT_FOUND"
        );
    }

    @ExceptionHandler(IneligibleManagerAccountException.class)
    public ResponseEntity<ProblemDetail> handleIneligibleAccount(
            IneligibleManagerAccountException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Conta nao pode ser gerente",
                exception.getMessage(),
                "INVALID_MANAGER_ACCOUNT"
        );
    }

    @ExceptionHandler(UserAlreadyManagesStationException.class)
    public ResponseEntity<ProblemDetail> handleAlreadyManager(
            UserAlreadyManagesStationException exception
    ) {
        return problem(
                HttpStatus.CONFLICT,
                "Conta ja e gerente",
                exception.getMessage(),
                "USER_ALREADY_MANAGES_STATION"
        );
    }

    @ExceptionHandler(StationHasNoManagerException.class)
    public ResponseEntity<ProblemDetail> handleNoManager(
            StationHasNoManagerException exception
    ) {
        return problem(
                HttpStatus.NOT_FOUND,
                "Posto sem gerente",
                exception.getMessage(),
                "STATION_MANAGER_NOT_FOUND"
        );
    }

    // Papel no token sem vinculo ativo (ex.: removido ha
    // pouco e o token ainda nao renovado).
    @ExceptionHandler(NotAStationManagerException.class)
    public ResponseEntity<ProblemDetail> handleNotManager(
            NotAStationManagerException exception
    ) {
        return problem(
                HttpStatus.FORBIDDEN,
                "Sem posto vinculado",
                exception.getMessage(),
                "NOT_A_STATION_MANAGER"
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
