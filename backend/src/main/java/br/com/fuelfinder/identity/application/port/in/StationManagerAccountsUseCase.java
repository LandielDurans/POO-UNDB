package br.com.fuelfinder.identity.application.port.in;

import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.util.Optional;

/**
 * Papel de gerente de posto, usado pelo modulo de
 * postos ao vincular, substituir ou remover gerentes.
 * O vinculo em si (qual posto) fica no modulo de postos.
 */
public interface StationManagerAccountsUseCase {

    /**
     * Conta que pode ser gerente: ativa e sem papel
     * administrativo.
     *
     * @throws br.com.fuelfinder.identity.application.exception.ManagerAccountNotFoundException
     * @throws br.com.fuelfinder.identity.application.exception.InvalidManagerAccountException
     */
    UserId findAssignable(Email email);

    void grant(UserId userId);

    /**
     * Remove o papel e encerra todas as sessoes do
     * usuario (2.8): os tokens antigos deixam de valer
     * na hora.
     */
    void revoke(UserId userId);

    Optional<AccountSummary> summary(UserId userId);

    record AccountSummary(UserId id, String name, Email email) {
    }
}
