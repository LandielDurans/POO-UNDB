package br.com.fuelfinder.station.adapter.in.web.dto;

import br.com.fuelfinder.station.domain.enums.ManagerEndReason;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssignManagerRequest(

        @NotBlank @Size(max = 254)
        @Schema(description = "E-mail of an active, non-administrative account",
                example = "gerente@example.com")
        String email,

        @Schema(description = "Why the current manager leaves; required when replacing")
        ManagerEndReason reason,

        @Size(max = 300)
        @Schema(description = "Required when reason is OTHER")
        String note

) {
}
