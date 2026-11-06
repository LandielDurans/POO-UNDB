package br.com.fuelfinder.navigation.application.model;

import br.com.fuelfinder.navigation.domain.valueobject.Coordinate;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

/**
 * Links para abrir o destino no Google Maps e no Waze
 * (especificacao 2.49), uteis tambem como alternativa
 * quando o calculo de rotas falha.
 *
 * Levam so a posicao do posto: a origem fica a cargo
 * do app de destino (localizacao atual do aparelho).
 */
public record ExternalNavigationLinks(URI googleMaps, URI waze) {

    public ExternalNavigationLinks {
        Objects.requireNonNull(googleMaps, "Link do Google Maps nao pode ser nulo.");
        Objects.requireNonNull(waze, "Link do Waze nao pode ser nulo.");
    }

    public static ExternalNavigationLinks forDestination(Coordinate destination) {
        Objects.requireNonNull(destination, "Destino nao pode ser nulo.");

        // Locale.ROOT: com locale pt-BR o separador decimal
        // viraria virgula e quebraria a URL.
        String point = String.format(
                Locale.ROOT,
                "%.6f%%2C%.6f",
                destination.latitude(),
                destination.longitude()
        );

        return new ExternalNavigationLinks(
                URI.create(
                        "https://www.google.com/maps/dir/?api=1&destination=" + point
                                + "&travelmode=driving&dir_action=navigate"
                ),
                URI.create("https://waze.com/ul?ll=" + point + "&navigate=yes")
        );
    }
}
