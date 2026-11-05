package br.com.fuelfinder.navigation.adapter.out.graphhopper.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Resposta 200 do POST /route, com points_encoded=false.
 * So os campos usados; o resto e ignorado.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GhRouteResponse(List<Path> paths, Info info) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Path(
            Double distance,
            Long time,
            LineString points,
            List<Instruction> instructions
    ) {
    }

    /** GeoJSON: coordinates em [longitude, latitude]. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LineString(String type, List<List<Double>> coordinates) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Instruction(
            String text,
            @JsonProperty("street_name") String streetName,
            Double distance,
            Long time,
            Integer sign,
            List<Integer> interval,
            @JsonProperty("exit_number") Integer exitNumber
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Info(
            List<String> copyrights,
            @JsonProperty("road_data_timestamp") String roadDataTimestamp
    ) {
    }
}
