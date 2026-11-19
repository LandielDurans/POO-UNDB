package br.com.fuelfinder.identity.adapter.config;

import br.com.fuelfinder.identity.application.port.in.ResetPasswordUseCase;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;

/**
 * Consumo do token, nova senha, revogacao das sessoes e
 * auditoria valem juntos: se algo falhar, o link
 * continua valido.
 */
final class TransactionalResetPasswordUseCase implements ResetPasswordUseCase {

    private final ResetPasswordUseCase delegate;
    private final TransactionTemplate transaction;

    TransactionalResetPasswordUseCase(ResetPasswordUseCase delegate, TransactionTemplate transaction) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
    }

    @Override
    public void reset(String token, String newPassword) {
        transaction.executeWithoutResult(status -> delegate.reset(token, newPassword));
    }
}
