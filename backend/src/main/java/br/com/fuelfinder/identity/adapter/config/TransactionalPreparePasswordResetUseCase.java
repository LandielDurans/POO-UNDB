package br.com.fuelfinder.identity.adapter.config;

import br.com.fuelfinder.identity.application.model.PasswordResetEmail;
import br.com.fuelfinder.identity.application.port.in.PreparePasswordResetUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;

import org.springframework.transaction.support.TransactionTemplate;

import java.util.Objects;
import java.util.Optional;

/**
 * A trava da conta, o intervalo minimo e o token novo
 * na mesma transacao; o envio fica de fora.
 */
final class TransactionalPreparePasswordResetUseCase implements PreparePasswordResetUseCase {

    private final PreparePasswordResetUseCase delegate;
    private final TransactionTemplate transaction;

    TransactionalPreparePasswordResetUseCase(PreparePasswordResetUseCase delegate, TransactionTemplate transaction) {
        this.delegate = Objects.requireNonNull(delegate);
        this.transaction = Objects.requireNonNull(transaction);
    }

    @Override
    public Optional<PasswordResetEmail> prepare(Email email) {
        return transaction.execute(status -> delegate.prepare(email));
    }
}
