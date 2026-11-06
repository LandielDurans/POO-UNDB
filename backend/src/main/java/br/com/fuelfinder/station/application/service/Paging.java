package br.com.fuelfinder.station.application.service;

final class Paging {

    private Paging() {
    }

    static void validate(int page, int size, int maxSize) {
        if (page < 0) {
            throw new IllegalArgumentException("Pagina nao pode ser negativa.");
        }

        if (size < 1 || size > maxSize) {
            throw new IllegalArgumentException(
                    "Tamanho da pagina deve estar entre 1 e " + maxSize + "."
            );
        }
    }
}
