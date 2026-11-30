package br.com.fuelfinder.review.domain.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * As quatro notas de uma avaliacao, de 1 a 5 (2.35).
 */
public record ReviewScores(int service, int cleanliness, int fuelQuality, int price) {

    private static final int MIN = 1;
    private static final int MAX = 5;

    public ReviewScores {
        requireRange(service, "Atendimento");
        requireRange(cleanliness, "Estrutura e limpeza");
        requireRange(fuelQuality, "Qualidade do combustivel");
        requireRange(price, "Preco");
    }

    /**
     * Nota geral: media das quatro, nunca informada pelo
     * usuario (2.36).
     */
    public BigDecimal overall() {
        return BigDecimal.valueOf(service + cleanliness + fuelQuality + price)
                .divide(BigDecimal.valueOf(4), 2, RoundingMode.HALF_UP);
    }

    private static void requireRange(int score, String criterion) {
        if (score < MIN || score > MAX) {
            throw new IllegalArgumentException(criterion + " deve ser uma nota de 1 a 5.");
        }
    }
}
