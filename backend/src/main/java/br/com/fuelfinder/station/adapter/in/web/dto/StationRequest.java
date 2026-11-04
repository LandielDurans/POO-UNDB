package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.application.port.in.StationDetailsCommand;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

@Schema(description = "Structural data of a station, set by an ADMIN")
public record StationRequest(

        @NotBlank @Size(max = 120)
        @Schema(example = "Posto Litoraneo")
        String name,

        @NotBlank @Size(max = 18)
        @Schema(
                description = "Numeric or alphanumeric CNPJ, with or without punctuation",
                example = "11.222.333/0001-81"
        )
        String cnpj,

        @Size(max = 60)
        @Schema(description = "Brand; omit for an unbranded station", example = "Ipiranga")
        String brand,

        @NotBlank @Size(max = 255)
        @Schema(example = "Av. Litoranea, 1000 - Calhau")
        String street,

        @NotBlank @Size(max = 100)
        @Schema(example = "Sao Luis")
        String city,

        @NotBlank @Size(min = 2, max = 2)
        @Schema(example = "MA")
        String state,

        @NotNull @DecimalMin("-90") @DecimalMax("90")
        @Schema(example = "-2.4945")
        Double latitude,

        @NotNull @DecimalMin("-180") @DecimalMax("180")
        @Schema(example = "-44.2470")
        Double longitude,

        @NotNull @Valid
        OpeningHoursRequest openingHours

) {
    public StationDetailsCommand toCommand() {
        return new StationDetailsCommand(
                name,
                Cnpj.of(cnpj),
                brand,
                new StationAddress(street, city, state),
                new GeoPoint(latitude, longitude),
                openingHours.toOpeningHours()
        );
    }

    @Schema(description = "Single daily schedule; closesAt may be after midnight")
    public record OpeningHoursRequest(

            @Schema(description = "true for 24-hour stations")
            boolean alwaysOpen,

            @Schema(type = "string", example = "06:00")
            LocalTime opensAt,

            @Schema(type = "string", example = "22:00")
            LocalTime closesAt

    ) {
        OpeningHours toOpeningHours() {
            return alwaysOpen
                    ? OpeningHours.twentyFourHours()
                    : OpeningHours.between(opensAt, closesAt);
        }
    }
}
