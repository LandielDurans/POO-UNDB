package br.com.fuelfinder.station.application.port.in;

import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;

import java.util.Objects;

/**
 * Dados estruturais de um posto, usados no cadastro e
 * na alteracao feitos pelo ADMIN.
 *
 * @param brand bandeira; nula para bandeira branca
 */
public record StationDetailsCommand(
        String name,
        Cnpj cnpj,
        String brand,
        StationAddress address,
        GeoPoint location,
        OpeningHours openingHours
) {

    public StationDetailsCommand {
        Objects.requireNonNull(name, "Nome nao pode ser nulo.");
        Objects.requireNonNull(cnpj, "CNPJ nao pode ser nulo.");
        Objects.requireNonNull(address, "Endereco nao pode ser nulo.");
        Objects.requireNonNull(location, "Localizacao nao pode ser nula.");
        Objects.requireNonNull(openingHours, "Horario nao pode ser nulo.");
    }
}
