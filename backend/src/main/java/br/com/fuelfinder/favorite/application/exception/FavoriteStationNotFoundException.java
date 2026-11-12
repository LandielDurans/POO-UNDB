package br.com.fuelfinder.favorite.application.exception;

public final class FavoriteStationNotFoundException extends RuntimeException {

    public FavoriteStationNotFoundException() {
        super("Posto nao encontrado ou inativo.");
    }
}
