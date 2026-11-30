package br.com.fuelfinder.review.adapter.in.web.dto;

import br.com.fuelfinder.review.domain.valueobject.ReviewScores;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * As quatro notas de 1 a 5 (2.35). A nota geral nao e
 * enviada: o backend calcula (2.36).
 */
public record ReviewRequest(

        @NotNull @Min(1) @Max(5)
        @Schema(description = "Atendimento", example = "5")
        Integer service,

        @NotNull @Min(1) @Max(5)
        @Schema(description = "Estrutura e limpeza", example = "4")
        Integer cleanliness,

        @NotNull @Min(1) @Max(5)
        @Schema(description = "Qualidade do combustivel", example = "5")
        Integer fuelQuality,

        @NotNull @Min(1) @Max(5)
        @Schema(description = "Preco", example = "3")
        Integer price,

        @Size(max = 500)
        @Schema(description = "Optional comment")
        String comment

) {
    public ReviewScores scores() {
        return new ReviewScores(service, cleanliness, fuelQuality, price);
    }
}
