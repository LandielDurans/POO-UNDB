package br.com.fuelfinder.identity.application.port.out;

import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.AccountPage;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.util.List;

/**
 * Busca de contas e auditoria, para a administracao.
 */
public interface AccountDirectory {

    /** Contas nao excluidas, das mais novas para as mais antigas. */
    AccountPage search(AccountQuery query);

    /**
     * Trava a linha da conta ate o fim da transacao:
     * duas alteracoes simultaneas nao se sobrepoem.
     *
     * @return false se a conta nao existir
     */
    boolean lock(UserId id);

    void record(AccountEvent event);

    List<AccountEvent> events(UserId userId, int offset, int limit);
}
