package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.domain.enums.OperationalReason;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UnavailabilityRequest(

        @NotNull
        OperationalReason reason,

        @Size(max = 300)
        @Schema(description = "Required when reason is OTHER")
        String note

) {
}
