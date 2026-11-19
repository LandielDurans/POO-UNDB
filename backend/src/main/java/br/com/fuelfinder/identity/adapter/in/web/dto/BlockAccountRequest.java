package br.com.fuelfinder.identity.adapter.in.web.dto;

import br.com.fuelfinder.identity.domain.enums.BlockReason;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BlockAccountRequest(

        @NotNull
        BlockReason reason,

        @Size(max = 300)
        @Schema(description = "Required when reason is OTHER")
        String note

) {
}
