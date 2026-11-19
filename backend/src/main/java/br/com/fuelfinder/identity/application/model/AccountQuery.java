package br.com.fuelfinder.identity.application.model;

import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;

/**
 * Filtros da busca de contas. Todos opcionais: o texto
 * procura no nome e no e-mail.
 */
public record AccountQuery(String text, UserStatus status, UserRole role, int page, int size) {

    public AccountQuery {
        text = text == null || text.isBlank() ? null : text.trim();
    }
}
