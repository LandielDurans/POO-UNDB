package br.com.fuelfinder.fuel.application.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Litros aproximados para um valor (2.30), com o preco
 * exibido. stale avisa que o preco pode estar
 * desatualizado; o calculo continua permitido.
 */
public record FuelEstimate(FuelView fuel, BigDecimal amount, BigDecimal liters) {

    public FuelEstimate {
        Objects.requireNonNull(fuel, "Combustivel nao pode ser nulo.");
        Objects.requireNonNull(amount, "Valor nao pode ser nulo.");
        Objects.requireNonNull(liters, "Litros nao podem ser nulos.");
    }
}
