package br.com.fuelfinder.fuel.application.exception;

import br.com.fuelfinder.fuel.application.plausibility.PlausibilityCheck;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Preco fora da faixa plausivel (2.23): nao e publicado
 * ate o gerente confirmar explicitamente.
 */
public final class PriceOutOfRangeException extends RuntimeException {

    private final transient PlausibilityCheck check;
    private final BigDecimal maxDeviation;

    public PriceOutOfRangeException(PlausibilityCheck check, BigDecimal maxDeviation) {
        super("Preco fora do padrao. Confirme para publicar.");
        this.check = Objects.requireNonNull(check);
        this.maxDeviation = Objects.requireNonNull(maxDeviation);
    }

    public PlausibilityCheck check() {
        return check;
    }

    public BigDecimal maxDeviation() {
        return maxDeviation;
    }
}
