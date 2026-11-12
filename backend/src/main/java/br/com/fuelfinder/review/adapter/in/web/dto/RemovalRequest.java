package br.com.fuelfinder.review.adapter.in.web.dto;

import br.com.fuelfinder.review.domain.enums.ModerationReason;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RemovalRequest(

        @NotNull
        ModerationReason reason,

        @Size(max = 300)
        @Schema(description = "Required when reason is OTHER")
        String note

) {
}
