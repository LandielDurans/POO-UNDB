package br.com.fuelfinder.station.domain.valueobject;

import java.time.LocalTime;
import java.util.Objects;

/**
 * Horario padrao de funcionamento, igual para todos
 * os dias (horarios por dia da semana ficam fora do MVP).
 *
 * Aceita faixas que passam da meia-noite, como
 * 18:00 as 02:00. O horario de abertura e incluido
 * e o de fechamento nao.
 */
public record OpeningHours(boolean alwaysOpen, LocalTime opensAt, LocalTime closesAt) {

    private static final OpeningHours TWENTY_FOUR_HOURS =
            new OpeningHours(true, null, null);

    public OpeningHours {
        if (alwaysOpen) {
            if (opensAt != null || closesAt != null) {
                throw new IllegalArgumentException(
                        "Posto 24 horas nao tem horario de abertura e fechamento."
                );
            }
        } else {
            // Dado de entrada ausente: erro de validacao, nao de programacao.
            if (opensAt == null || closesAt == null) {
                throw new IllegalArgumentException(
                        "Informe abertura e fechamento, ou marque 24 horas."
                );
            }

            if (opensAt.equals(closesAt)) {
                throw new IllegalArgumentException(
                        "Abertura e fechamento iguais: use o horario 24 horas."
                );
            }
        }
    }

    public static OpeningHours twentyFourHours() {
        return TWENTY_FOUR_HOURS;
    }

    public static OpeningHours between(LocalTime opensAt, LocalTime closesAt) {
        return new OpeningHours(false, opensAt, closesAt);
    }

    public boolean isOpenAt(LocalTime time) {
        Objects.requireNonNull(time, "Horario nao pode ser nulo.");

        if (alwaysOpen) {
            return true;
        }

        if (opensAt.isBefore(closesAt)) {
            return !time.isBefore(opensAt) && time.isBefore(closesAt);
        }

        // Passa da meia-noite.
        return !time.isBefore(opensAt) || time.isBefore(closesAt);
    }
}
