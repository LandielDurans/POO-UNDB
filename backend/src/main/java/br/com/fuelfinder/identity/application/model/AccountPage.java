package br.com.fuelfinder.identity.application.model;

import java.util.List;

public record AccountPage(List<AccountView> items, int page, int size, long total) {

    public AccountPage {
        items = List.copyOf(items);
    }
}
