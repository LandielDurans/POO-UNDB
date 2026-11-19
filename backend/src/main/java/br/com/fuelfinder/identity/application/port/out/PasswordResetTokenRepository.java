package br.com.fuelfinder.identity.application.port.out;

import br.com.fuelfinder.identity.application.model.VerificationTokenDigest;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import java.time.Instant;
import java.util.Optional;

/**
 * Tokens de redefinicao de senha, guardados so pelo
 * SHA-256.
 */
public interface PasswordResetTokenRepository {

    /** Quando foi emitido o ultimo token do usuario, usado ou nao. */
    Optional<Instant> lastIssuedAt(UserId userId);

    /** Revoga os pendentes do usuario e grava o novo. */
    void issue(UserId userId, VerificationTokenDigest digest, Instant issuedAt, Instant expiresAt);

    /**
     * Consome o token se estiver pendente e valido, numa
     * unica instrucao: dois usos simultaneos nao passam.
     */
    Optional<UserId> consume(VerificationTokenDigest digest, Instant now);

    int revokePending(UserId userId, Instant now);
}
