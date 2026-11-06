package br.com.fuelfinder.fuel.adapter.in.web.dto;

import br.com.fuelfinder.fuel.domain.enums.OperationalReason;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PublishPriceRequest(

        @NotNull
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("99.999")
        @Digits(integer = 2, fraction = 3)
        @Schema(description = "BRL per liter", example = "5.899")
        BigDecimal price,

        // Boolean: o campo e opcional (ausente = false).
        @Schema(description = "Explicit confirmation of a price outside the plausible range",
                defaultValue = "false")
        Boolean confirmOutlier,

        @Schema(description = "Optional operational justification")
        OperationalReason justification,

        @Size(max = 300)
        @Schema(description = "Required when justification is OTHER")
        String justificationNote

) {
    public boolean confirmed() {
        return Boolean.TRUE.equals(confirmOutlier);
    }
}
