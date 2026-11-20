package br.com.fuelfinder.identity.adapter.in.web;

import br.com.fuelfinder.identity.application.exception.AccountActionNotAllowedException;
import br.com.fuelfinder.identity.application.exception.AccountNotFoundException;
import br.com.fuelfinder.identity.application.exception.InvalidAccountStateException;
import br.com.fuelfinder.identity.application.exception.SessionNotFoundException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Erros da administracao de contas e do perfil, com
 * "code" estavel.
 */
@RestControllerAdvice
public class AccountHttpExceptionHandler {

    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(AccountNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Conta nao encontrada", exception.getMessage(), "USER_NOT_FOUND");
    }

    @ExceptionHandler(AccountActionNotAllowedException.class)
    public ResponseEntity<ProblemDetail> handleNotAllowed(AccountActionNotAllowedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Operacao nao permitida", exception.getMessage(), "ACCOUNT_ACTION_NOT_ALLOWED");
    }

    @ExceptionHandler(InvalidAccountStateException.class)
    public ResponseEntity<ProblemDetail> handleState(InvalidAccountStateException exception) {
        return problem(HttpStatus.CONFLICT, "Estado da conta", exception.getMessage(), "INVALID_ACCOUNT_STATE");
    }

    @ExceptionHandler(SessionNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleSession(SessionNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Sessao nao encontrada", exception.getMessage(), "SESSION_NOT_FOUND");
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
