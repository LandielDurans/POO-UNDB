package br.com.fuelfinder.identity.adapter.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordResetConfirmation(

        @NotBlank
        @Size(max = 512)
        @Schema(description = "Token from the link in the email", accessMode = Schema.AccessMode.WRITE_ONLY)
        String token,

        @NotBlank
        @Size(max = 512)
        @Schema(description = "8 to 128 characters", accessMode = Schema.AccessMode.WRITE_ONLY)
        String newPassword

) {
    @Override
    public String toString() {
        return "PasswordResetConfirmation[REDACTED]";
    }
}
