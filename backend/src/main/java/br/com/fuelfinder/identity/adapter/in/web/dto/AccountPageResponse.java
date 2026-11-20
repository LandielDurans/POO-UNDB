package br.com.fuelfinder.identity.adapter.in.web.dto;

import br.com.fuelfinder.identity.application.model.AccountPage;

import java.util.List;

public record AccountPageResponse(List<AccountResponse> items, int page, int size, long total) {

    public static AccountPageResponse of(AccountPage page) {
        return new AccountPageResponse(
                page.items().stream().map(AccountResponse::of).toList(),
                page.page(),
                page.size(),
                page.total()
        );
    }
}
