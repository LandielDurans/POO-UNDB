package br.com.fuelfinder.fuel.domain.enums;

/**
 * Combustiveis suportados (2.17). Um novo combustivel
 * entra aqui e no CHECK da tabela, por migracao.
 */
public enum FuelType {
    /** Gasolina comum. */
    REGULAR_GASOLINE,
    /** Gasolina aditivada. */
    PREMIUM_GASOLINE,
    /** Diesel comum. */
    DIESEL,
    DIESEL_S10,
    /** Etanol (alcool). */
    ETHANOL
}
