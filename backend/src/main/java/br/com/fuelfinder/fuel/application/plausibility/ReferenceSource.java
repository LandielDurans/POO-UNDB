package br.com.fuelfinder.fuel.application.plausibility;

public enum ReferenceSource {
    /** Media do proprio posto nos ultimos dias (2.20). */
    STATION_HISTORY,
    /** Media dos outros postos ativos da mesma cidade. */
    CITY_AVERAGE
}
