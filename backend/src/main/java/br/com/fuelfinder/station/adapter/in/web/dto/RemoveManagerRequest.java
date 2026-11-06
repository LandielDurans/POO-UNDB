package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.domain.enums.ManagerEndReason;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RemoveManagerRequest(

        @NotNull
        @Schema(description = "DISMISSED, FIRED, ROLE_CHANGE or OTHER")
        ManagerEndReason reason,

        @Size(max = 300)
        @Schema(description = "Required when reason is OTHER")
        String note

) {
}
