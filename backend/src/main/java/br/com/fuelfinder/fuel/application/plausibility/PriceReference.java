package br.com.fuelfinder.fuel.application.plausibility;

import br.com.fuelfinder.fuel.application.model.FuelStation;
import br.com.fuelfinder.fuel.domain.enums.FuelType;

import java.util.Optional;

/**
 * Uma referencia de mercado para conferir um preco
 * (2.23). Vazio quando nao ha dados suficientes. A ANP
 * entra depois como mais uma implementacao.
 */
public interface PriceReference {

    Optional<ReferencePrice> find(FuelStation station, FuelType fuel);
}
