package br.com.fuelfinder.ranking.application.port.in;

import br.com.fuelfinder.ranking.application.model.StationRanking;

/**
 * Ranking de postos ativos proximos: mais barato, mais
 * proximo ou melhor custo-beneficio (2.31 a 2.33).
 */
public interface RankStationsUseCase {

    StationRanking rank(RankingQuery query);
}
