package br.com.fuelfinder.identity.application.port.in;

import br.com.fuelfinder.identity.application.model.SessionView;
import br.com.fuelfinder.identity.application.model.UserProfile;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.util.List;
import java.util.UUID;

/**
 * O proprio usuario cuidando da conta: perfil (2.51) e
 * sessoes (2.4).
 */
public interface ManageOwnAccountUseCase {

    /**
     * Troca o nome, com registro na auditoria. O mesmo
     * nome de antes nao gera registro.
     */
    UserProfile rename(UserId userId, String name);

    /** Sessoes ativas, a mais recente primeiro. */
    List<SessionView> sessions(UserId userId);

    /**
     * Encerra uma sessao propria e ativa.
     *
     * @throws br.com.fuelfinder.identity.application.exception.SessionNotFoundException
     */
    void revokeSession(UserId userId, UUID sessionId);
}
