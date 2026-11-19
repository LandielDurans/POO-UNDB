package br.com.fuelfinder.identity.adapter.in.web;

import br.com.fuelfinder.identity.adapter.in.web.dto.PasswordResetConfirmation;
import br.com.fuelfinder.identity.adapter.in.web.dto.PasswordResetRequest;
import br.com.fuelfinder.identity.application.port.in.RequestPasswordResetUseCase;
import br.com.fuelfinder.identity.application.port.in.ResetPasswordUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

/**
 * Recuperacao de senha por e-mail (2.3). As duas rotas
 * sao publicas.
 */
@RestController
@RequestMapping("/api/v1/auth/password-reset")
@Tag(
        name = "Authentication",
        description = "Local registration, account verification and sessions"
)
public class AuthPasswordResetController {

    private final RequestPasswordResetUseCase request;
    private final ResetPasswordUseCase reset;

    public AuthPasswordResetController(RequestPasswordResetUseCase request, ResetPasswordUseCase reset) {
        this.request = Objects.requireNonNull(request);
        this.reset = Objects.requireNonNull(reset);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "requestPasswordReset",
            summary = "Request a password reset link by email",
            description = """
                    Always returns 202, whether or not the email has an
                    account, so the response does not reveal who is
                    registered. An active account with a password gets
                    a single-use link valid for 30 minutes, at most one
                    email every 2 minutes.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Request accepted"),
            @ApiResponse(responseCode = "400", description = "Invalid email format")
    })
    public void request(@Valid @RequestBody PasswordResetRequest body) {
        request.request(Email.of(body.email()));
    }

    @PostMapping(value = "/confirm", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "confirmPasswordReset",
            summary = "Set a new password with the token from the email",
            description = """
                    Ends every session of the account. A password that
                    breaks the policy returns 400 and does not use up
                    the link.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Password changed; log in again"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Weak password, or invalid, expired, used or replaced token "
                            + "(code INVALID_PASSWORD_RESET_TOKEN)"
            )
    })
    public void confirm(@Valid @RequestBody PasswordResetConfirmation body) {
        reset.reset(body.token(), body.newPassword());
    }
}
