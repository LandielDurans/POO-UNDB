package br.com.fuelfinder.ranking.application.port.out;

import br.com.fuelfinder.ranking.application.model.NearbyCandidate;

import java.util.List;

/**
 * Postos ativos proximos, do modulo de postos.
 */
public interface RankingStations {

    /**
     * @throws IllegalArgumentException posicao, raio ou limite invalidos
     */
    List<NearbyCandidate> nearby(double latitude, double longitude, double radiusMeters, int limit);
}
