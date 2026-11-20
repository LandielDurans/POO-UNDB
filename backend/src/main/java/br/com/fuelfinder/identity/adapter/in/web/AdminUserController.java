package br.com.fuelfinder.identity.adapter.in.web;

import br.com.fuelfinder.identity.adapter.in.web.dto.AccountEventResponse;
import br.com.fuelfinder.identity.adapter.in.web.dto.AccountPageResponse;
import br.com.fuelfinder.identity.adapter.in.web.dto.AccountResponse;
import br.com.fuelfinder.identity.adapter.in.web.dto.BlockAccountRequest;
import br.com.fuelfinder.identity.application.model.AccountQuery;
import br.com.fuelfinder.identity.application.port.in.AdministerAccountsUseCase;
import br.com.fuelfinder.identity.domain.enums.UserRole;
import br.com.fuelfinder.identity.domain.enums.UserStatus;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Administracao de contas. Todo /api/v1/admin/** exige
 * ADMIN; o papel ADMIN em si (admin-role) exige
 * SUPER_ADMIN, na configuracao de seguranca.
 */
@RestController
@RequestMapping(value = "/api/v1/admin/users", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Accounts (admin)", description = "Account search, ADMIN role and blocking")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserController {

    private final AdministerAccountsUseCase accounts;

    public AdminUserController(AdministerAccountsUseCase accounts) {
        this.accounts = Objects.requireNonNull(accounts);
    }

    @GetMapping
    @Operation(
            operationId = "searchAccounts",
            summary = "Search accounts by name or email, newest first",
            description = "Deleted accounts are not listed."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of accounts"),
            @ApiResponse(responseCode = "400", description = "Invalid filter or paging (size 1 to 100)"),
            @ApiResponse(responseCode = "403", description = "Not an ADMIN")
    })
    public ResponseEntity<AccountPageResponse> search(
            @Parameter(description = "Part of the name or email") @RequestParam(required = false) String q,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) UserRole role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return noStore(AccountPageResponse.of(
                accounts.search(new AccountQuery(q, status, role, page, size))
        ));
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getAccount", summary = "Get one account")
    @ApiResponse(responseCode = "404", description = "Unknown or deleted account (USER_NOT_FOUND)")
    public ResponseEntity<AccountResponse> find(@PathVariable UUID id) {
        return noStore(AccountResponse.of(accounts.find(UserId.from(id))));
    }

    @PutMapping("/{id}/admin-role")
    @Operation(
            operationId = "grantAdminRole",
            summary = "Promote an account to ADMIN (SUPER_ADMIN only, audited)",
            description = """
                    Idempotent. The new role reaches the account on its
                    next token refresh or login.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Account is ADMIN"),
            @ApiResponse(responseCode = "403", description = "Not a SUPER_ADMIN, or the target is the SUPER_ADMIN "
                    + "(ACCESS_DENIED or ACCOUNT_ACTION_NOT_ALLOWED)"),
            @ApiResponse(responseCode = "404", description = "Unknown account (USER_NOT_FOUND)"),
            @ApiResponse(responseCode = "409", description = "Account not active, or a station manager "
                    + "(INVALID_ACCOUNT_STATE)")
    })
    public AccountResponse grantAdmin(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return AccountResponse.of(accounts.grantAdmin(UserId.from(id), AuthenticatedUser.idOf(jwt)));
    }

    @DeleteMapping("/{id}/admin-role")
    @Operation(
            operationId = "revokeAdminRole",
            summary = "Remove the ADMIN role (SUPER_ADMIN only, audited)",
            description = "Idempotent. Every session of the account ends at once."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Account is no longer ADMIN"),
            @ApiResponse(responseCode = "403", description = "Not a SUPER_ADMIN, or the target is the SUPER_ADMIN"),
            @ApiResponse(responseCode = "404", description = "Unknown account (USER_NOT_FOUND)")
    })
    public AccountResponse revokeAdmin(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return AccountResponse.of(accounts.revokeAdmin(UserId.from(id), AuthenticatedUser.idOf(jwt)));
    }

    @PostMapping(value = "/{id}/block", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "blockAccount",
            summary = "Block an account (audited)",
            description = """
                    Ends every session; new logins get ACCOUNT_BLOCKED.
                    An ADMIN blocks regular accounts and station managers;
                    only the SUPER_ADMIN blocks an ADMIN. Nobody blocks
                    their own account or the SUPER_ADMIN.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Account blocked"),
            @ApiResponse(responseCode = "400", description = "Missing reason, or OTHER without a note"),
            @ApiResponse(responseCode = "403", description = "Not allowed for this account (ACCOUNT_ACTION_NOT_ALLOWED)"),
            @ApiResponse(responseCode = "404", description = "Unknown account (USER_NOT_FOUND)"),
            @ApiResponse(responseCode = "409", description = "Already blocked or not active (INVALID_ACCOUNT_STATE)")
    })
    public AccountResponse block(
            @PathVariable UUID id,
            @Valid @RequestBody BlockAccountRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return AccountResponse.of(accounts.block(
                UserId.from(id),
                AuthenticatedUser.idOf(jwt),
                request.reason(),
                request.note()
        ));
    }

    @DeleteMapping("/{id}/block")
    @Operation(operationId = "unblockAccount", summary = "Unblock an account (audited)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Account active again"),
            @ApiResponse(responseCode = "403", description = "Not allowed for this account (ACCOUNT_ACTION_NOT_ALLOWED)"),
            @ApiResponse(responseCode = "404", description = "Unknown account (USER_NOT_FOUND)"),
            @ApiResponse(responseCode = "409", description = "Account is not blocked (INVALID_ACCOUNT_STATE)")
    })
    public AccountResponse unblock(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return AccountResponse.of(accounts.unblock(UserId.from(id), AuthenticatedUser.idOf(jwt)));
    }

    @GetMapping("/{id}/events")
    @Operation(
            operationId = "getAccountAudit",
            summary = "Audit trail of an account, newest first (2.55)",
            description = "Role changes, blocks and profile name changes."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "400", description = "Invalid paging (size 1 to 100)"),
            @ApiResponse(responseCode = "404", description = "Unknown account (USER_NOT_FOUND)")
    })
    public ResponseEntity<List<AccountEventResponse>> events(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return noStore(accounts.events(UserId.from(id), page, size).stream()
                .map(AccountEventResponse::of)
                .toList());
    }

    // Dados pessoais: nada de cache no navegador ou proxy.
    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
