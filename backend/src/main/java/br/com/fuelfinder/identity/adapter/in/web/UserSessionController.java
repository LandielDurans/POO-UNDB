package br.com.fuelfinder.identity.adapter.in.web;

import br.com.fuelfinder.identity.adapter.in.web.dto.SessionResponse;
import br.com.fuelfinder.identity.adapter.security.JwtAccessTokenIssuer;
import br.com.fuelfinder.identity.application.port.in.ManageOwnAccountUseCase;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Sessoes do proprio usuario (2.4): ver onde a conta
 * esta aberta e encerrar uma sessao especifica.
 */
@RestController
@RequestMapping(value = "/api/v1/users/me/sessions", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Users", description = "Authenticated user's account")
@SecurityRequirement(name = "bearerAuth")
public class UserSessionController {

    private final ManageOwnAccountUseCase account;

    public UserSessionController(ManageOwnAccountUseCase account) {
        this.account = Objects.requireNonNull(account);
    }

    @GetMapping
    @Operation(
            operationId = "listMySessions",
            summary = "List my active sessions, most recently used first",
            description = "current is true for the session of the token that made the request."
    )
    @ApiResponse(responseCode = "401", description = "Not authenticated")
    public List<SessionResponse> list(@AuthenticationPrincipal Jwt jwt) {
        String current = jwt.getClaimAsString(JwtAccessTokenIssuer.SESSION_CLAIM);

        return account.sessions(AuthenticatedUser.idOf(jwt)).stream()
                .map(session -> SessionResponse.of(session, current))
                .toList();
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "revokeMySession",
            summary = "End one of my sessions",
            description = "Ending the current session also invalidates the token used for this request."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Session ended"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "404", description = "No active session of mine with this id (SESSION_NOT_FOUND)")
    })
    public void revoke(@PathVariable UUID sessionId, @AuthenticationPrincipal Jwt jwt) {
        account.revokeSession(AuthenticatedUser.idOf(jwt), sessionId);
    }
}
