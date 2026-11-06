package br.com.fuelfinder.station.application.port.out;

import java.util.Optional;
import java.util.UUID;

/**
 * Contas de usuario e o papel de gerente, que ficam no
 * modulo identity.
 */
public interface ManagerAccounts {

    /**
     * @throws br.com.fuelfinder.station.application.exception.UnknownManagerAccountException
     * @throws br.com.fuelfinder.station.application.exception.IneligibleManagerAccountException
     */
    UUID findAssignable(String email);

    void grantRole(UUID userId);

    /**
     * Remove o papel e encerra as sessoes da conta.
     */
    void revokeRole(UUID userId);

    Optional<ManagerAccount> find(UUID userId);

    record ManagerAccount(UUID id, String name, String email) {
    }
}
