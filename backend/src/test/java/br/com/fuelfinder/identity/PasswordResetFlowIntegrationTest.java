package br.com.fuelfinder.identity;

import br.com.fuelfinder.identity.adapter.security.Sha256VerificationTokenDigester;
import br.com.fuelfinder.identity.application.port.in.PrepareEmailVerificationUseCase;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserCommand;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserUseCase;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailCommand;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Recuperacao de senha de ponta a ponta (2.3), com
 * PostgreSQL e SMTP reais: pedido -> e-mail -> link ->
 * nova senha, sessoes antigas encerradas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class PasswordResetFlowIntegrationTest {

    private static final String LINK_BASE = "http://localhost:3000/redefinir-senha";
    private static final String PASSWORD = "Senha2026";
    private static final String NEW_PASSWORD = "NovaSenha2026";

    private static final Pattern MESSAGE_ID = Pattern.compile("\"ID\":\"([^\"]+)\"");
    private static final Pattern TOKEN =
            Pattern.compile(Pattern.quote(LINK_BASE) + "\\?token=([A-Za-z0-9_-]+)");

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_password_reset_test")
                    .withUsername("fuelfinder_test")
                    .withPassword("integration-test-only");

    @Container
    static final GenericContainer<?> mailpit =
            new GenericContainer<>(DockerImageName.parse("axllent/mailpit:v1.27.10"))
                    .withExposedPorts(1025, 8025);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.mail.host", mailpit::getHost);
        registry.add("spring.mail.port", () -> mailpit.getMappedPort(1025));
        registry.add("app.identity.password-reset.link-base-url", () -> LINK_BASE);
    }

    private final HttpClient http = HttpClient.newHttpClient();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RegisterLocalUserUseCase registration;

    @Autowired
    private PrepareEmailVerificationUseCase preparation;

    @Autowired
    private VerifyEmailUseCase verification;

    @Test
    void shouldResetPasswordThroughTheEmailLinkAndEndOldSessions() throws Exception {
        String email = activeUser();
        String oldAccess = login(email, PASSWORD);

        requestReset(email).andExpect(status().isAccepted());

        String token = awaitResetTokens(email, 1).get(0);

        // So o digest fica no banco.
        String digest = jdbc.queryForObject(
                "SELECT digest FROM identity_password_reset_tokens WHERE consumed_at IS NULL AND revoked_at IS NULL "
                        + "AND user_id = (SELECT id FROM identity_users WHERE email = ?)",
                String.class,
                email
        );
        assertEquals(new Sha256VerificationTokenDigester().digest(token).value(), digest);

        // Senha fraca: 400, e o link continua valendo.
        confirm(token, "curta").andExpect(status().isBadRequest());

        confirm(token, NEW_PASSWORD).andExpect(status().isNoContent());

        // Sessoes antigas caem; vale so a senha nova.
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + oldAccess))
                .andExpect(status().isUnauthorized());
        loginRequest(email, PASSWORD).andExpect(status().isUnauthorized());
        login(email, NEW_PASSWORD);

        // Uso unico.
        confirm(token, "OutraSenha2026")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));

        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM identity_account_events WHERE action = 'PASSWORD_RESET' "
                        + "AND user_id = (SELECT id FROM identity_users WHERE email = ?)",
                Integer.class,
                email
        ));
    }

    @Test
    void shouldAnswerTheSameForUnknownEmailsAndLimitRepeatedRequests() throws Exception {
        String unknown = "ninguem-" + UUID.randomUUID() + "@example.com";
        requestReset(unknown).andExpect(status().isAccepted());

        String email = activeUser();
        requestReset(email).andExpect(status().isAccepted());
        awaitResetTokens(email, 1);

        // Segundo pedido dentro de 2 minutos: aceito, mas sem novo e-mail.
        requestReset(email).andExpect(status().isAccepted());
        Thread.sleep(1500);

        assertEquals(1, resetTokens(email).size());
        assertEquals(0, resetTokens(unknown).size());

        requestReset("nao-e-email").andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectInvalidAndReplacedTokens() throws Exception {
        confirm("token-inventado", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_RESET_TOKEN"));

        String email = activeUser();
        requestReset(email).andExpect(status().isAccepted());
        String first = awaitResetTokens(email, 1).get(0);

        // Um pedido novo (passado o intervalo) substitui o anterior.
        jdbc.update(
                "UPDATE identity_password_reset_tokens SET issued_at = issued_at - INTERVAL '3 minutes' "
                        + "WHERE user_id = (SELECT id FROM identity_users WHERE email = ?)",
                email
        );
        requestReset(email).andExpect(status().isAccepted());
        List<String> tokens = awaitResetTokens(email, 2);
        String second = tokens.stream().filter(token -> !token.equals(first)).findFirst().orElseThrow();

        confirm(first, NEW_PASSWORD).andExpect(status().isBadRequest());
        confirm(second, NEW_PASSWORD).andExpect(status().isNoContent());

        // Conta bloqueada nao recupera o acesso pelo link.
        String blocked = activeUser();
        requestReset(blocked).andExpect(status().isAccepted());
        String blockedToken = awaitResetTokens(blocked, 1).get(0);
        jdbc.update("UPDATE identity_users SET status = 'BLOCKED' WHERE email = ?", blocked);

        confirm(blockedToken, NEW_PASSWORD).andExpect(status().isBadRequest());
        assertFalse(jdbc.queryForObject(
                "SELECT consumed_at IS NOT NULL FROM identity_password_reset_tokens "
                        + "WHERE user_id = (SELECT id FROM identity_users WHERE email = ?)",
                Boolean.class,
                blocked
        ));
    }

    private ResultActions requestReset(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/password-reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\"}".formatted(email)));
    }

    private ResultActions confirm(String token, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/password-reset/confirm")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\": \"%s\", \"newPassword\": \"%s\"}".formatted(token, password)));
    }

    private String activeUser() {
        String email = "reset-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(new RegisterLocalUserCommand("Maria Silva", Email.of(email), PASSWORD));
        verification.execute(new VerifyEmailCommand(preparation.execute(userId).orElseThrow().token()));
        return email;
    }

    private String login(String email, String password) throws Exception {
        String body = loginRequest(email, password)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions loginRequest(String email, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)));
    }

    // O pedido roda em segundo plano: espera o e-mail chegar.
    private List<String> awaitResetTokens(String email, int expected) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            List<String> tokens = resetTokens(email);

            if (tokens.size() >= expected) {
                return tokens;
            }

            Thread.sleep(100);
        }

        throw new AssertionError("E-mail de redefinicao nao chegou ao Mailpit.");
    }

    private List<String> resetTokens(String email) throws Exception {
        String search = mailpitGet("/api/v1/search?query="
                + URLEncoder.encode("to:" + email, StandardCharsets.UTF_8));

        List<String> tokens = new ArrayList<>();
        Matcher ids = MESSAGE_ID.matcher(search);

        while (ids.find()) {
            Matcher token = TOKEN.matcher(mailpitGet("/api/v1/message/" + ids.group(1)));

            if (token.find()) {
                tokens.add(token.group(1));
            }
        }

        return tokens;
    }

    private String mailpitGet(String path) throws Exception {
        HttpResponse<String> response = http.send(
                HttpRequest.newBuilder(URI.create(
                        "http://" + mailpit.getHost() + ":" + mailpit.getMappedPort(8025) + path
                )).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );

        assertTrue(response.statusCode() == 200, "Mailpit respondeu " + response.statusCode());

        return response.body();
    }
}
