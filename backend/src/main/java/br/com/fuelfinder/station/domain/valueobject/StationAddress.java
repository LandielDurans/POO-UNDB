package br.com.fuelfinder.station.domain.valueobject;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Endereco textual da unidade. A posicao exata fica
 * em {@link GeoPoint}.
 */
public record StationAddress(String street, String city, String state) {

    private static final Set<String> STATES = Set.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO",
            "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI",
            "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO"
    );

    public StationAddress {
        street = requireText(street, "Endereco", 255);
        city = requireText(city, "Cidade", 100);

        Objects.requireNonNull(state, "UF nao pode ser nula.");
        state = state.trim().toUpperCase(Locale.ROOT);

        if (!STATES.contains(state)) {
            throw new IllegalArgumentException("UF invalida: " + state);
        }
    }

    static String requireText(String value, String field, int maxLength) {
        Objects.requireNonNull(value, field + " nao pode ser nulo.");

        String normalized = value.trim().replaceAll("\\s+", " ");

        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(field + " nao pode ser vazio.");
        }

        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(
                    field + " deve ter no maximo " + maxLength + " caracteres."
            );
        }

        return normalized;
    }
}
