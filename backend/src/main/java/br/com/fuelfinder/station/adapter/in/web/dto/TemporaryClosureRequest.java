package br.com.fuelfinder.station.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TemporaryClosureRequest(

        @NotBlank @Size(max = 200)
        @Schema(description = "Shown to users and kept in the audit log",
                example = "Manutencao das bombas")
        String reason

) {
}
