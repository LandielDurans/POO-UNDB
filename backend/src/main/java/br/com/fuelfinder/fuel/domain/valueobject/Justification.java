package br.com.fuelfinder.fuel.domain.valueobject;

import br.com.fuelfinder.fuel.domain.enums.OperationalReason;

import java.util.Objects;

/**
 * Motivo operacional com descricao opcional; OTHER
 * exige descricao (2.25).
 */
public record Justification(OperationalReason reason, String note) {

    private static final int MAX_NOTE_LENGTH = 300;

    public Justification {
        Objects.requireNonNull(reason, "Motivo e obrigatorio.");
        note = normalize(note);

        if (reason == OperationalReason.OTHER && note == null) {
            throw new IllegalArgumentException("Motivo OTHER exige uma descricao.");
        }
    }

    public static Justification of(OperationalReason reason, String note) {
        return new Justification(reason, note);
    }

    public String describe() {
        return note == null ? reason.name() : reason.name() + ": " + note;
    }

    private static String normalize(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }

        String normalized = note.trim().replaceAll("\\s+", " ");

        if (normalized.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException(
                    "Descricao deve ter no maximo " + MAX_NOTE_LENGTH + " caracteres."
            );
        }

        return normalized;
    }
}
