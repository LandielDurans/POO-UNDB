package br.com.fuelfinder.station.application.model;

import br.com.fuelfinder.station.domain.enums.OperatingStatus;
import br.com.fuelfinder.station.domain.model.Station;

import java.util.Objects;

/**
 * Posto com a situacao de atendimento calculada no
 * momento da consulta.
 */
public record StationView(Station station, OperatingStatus operatingStatus) {

    public StationView {
        Objects.requireNonNull(station, "Posto nao pode ser nulo.");
        Objects.requireNonNull(operatingStatus, "Situacao nao pode ser nula.");
    }
}
