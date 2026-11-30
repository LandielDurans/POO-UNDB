package br.com.fuelfinder.identity.adapter.in.web.dto;

import br.com.fuelfinder.identity.application.model.AccountView;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Account as seen by administrators")
public record AccountResponse(
        UUID id,
        @Schema(example = "Maria Silva") String name,
        @Schema(example = "maria@example.com") String email,
        @Schema(example = "[\"ADMIN\", \"USER\"]") List<String> roles,
        @Schema(example = "ACTIVE") String status,
        Instant createdAt
) {

    public static AccountResponse of(AccountView account) {
        return new AccountResponse(
                account.id().value(),
                account.name(),
                account.email().value(),
                account.roles().stream().map(Enum::name).sorted().toList(),
                account.status().name(),
                account.createdAt()
        );
    }
}
