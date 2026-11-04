package br.com.fuelfinder.navigation.adapter.out.graphhopper.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Resposta 400 do GraphHopper.
 *
 * O campo "message" fica de fora de proposito: ele traz
 * as coordenadas ("Point 0 is out of bounds: lat,lon"),
 * entao nem chega a ser lido.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GhErrorResponse(List<Hint> hints) {

    /**
     * @param details    nome completo da classe da excecao,
     *                   ex.: com.graphhopper.util.exceptions.PointOutOfBoundsException
     * @param pointIndex ponto com problema: 0 = origem, 1 = destino
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hint(
            String details,
            @JsonProperty("point_index") Integer pointIndex
    ) {
    }
}
