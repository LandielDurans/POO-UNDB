package br.com.fuelfinder.navigation.application.port.in;

import br.com.fuelfinder.navigation.application.model.RouteToStation;

/**
 * Calcula a rota de carro ate um posto ativo.
 *
 * Sem estado: recalcular e chamar de novo com a posicao
 * atual (especificacao 2.47/2.48).
 *
 * @throws br.com.fuelfinder.navigation.application.exception.DestinationNotFoundException
 *         posto inexistente ou inativo
 * @throws br.com.fuelfinder.navigation.application.exception.RouteCalculationFailedException
 *         rota impossivel ou motor de rotas indisponivel
 */
public interface PlanRouteUseCase {

    RouteToStation plan(PlanRouteCommand command);
}
