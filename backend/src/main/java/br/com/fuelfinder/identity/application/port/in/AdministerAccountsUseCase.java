package br.com.fuelfinder.identity.application.port.in;

import br.com.fuelfinder.identity.application.model.AccountEvent;
import br.com.fuelfinder.identity.application.model.AccountPage;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.application.model.AccountView;
import br.com.fuelfinder.identity.domain.enums.BlockReason;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.util.List;

/**
 * Administracao de contas (2.2, 2.4, 2.5, 2.55).
 *
 * O ator e sempre relido do banco: papel e status no
 * token podem estar defasados ate a proxima renovacao.
 *
 * @throws br.com.fuelfinder.identity.application.exception.AccountNotFoundException
 * @throws br.com.fuelfinder.identity.application.exception.AccountActionNotAllowedException
 * @throws br.com.fuelfinder.identity.application.exception.InvalidAccountStateException
 */
public interface AdministerAccountsUseCase {

    int MAX_PAGE_SIZE = 100;

    AccountPage search(AccountQuery query);

    AccountView find(UserId id);

    /**
     * So o SUPER_ADMIN. O papel chega ao promovido na
     * proxima renovacao do token.
     */
    AccountView grantAdmin(UserId targetId, UserId actorId);

    /**
     * So o SUPER_ADMIN. Encerra todas as sessoes do
     * rebaixado (2.4).
     */
    AccountView revokeAdmin(UserId targetId, UserId actorId);

    /**
     * Encerra todas as sessoes da conta; novos logins
     * respondem ACCOUNT_BLOCKED. OTHER exige observacao.
     */
    AccountView block(UserId targetId, UserId actorId, BlockReason reason, String note);

    AccountView unblock(UserId targetId, UserId actorId);

    /** Auditoria da conta, mais recente primeiro. */
    List<AccountEvent> events(UserId targetId, int page, int size);
}
