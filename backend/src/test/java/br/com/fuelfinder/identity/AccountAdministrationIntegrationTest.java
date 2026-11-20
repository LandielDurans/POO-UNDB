package br.com.fuelfinder.identity;

import br.com.fuelfinder.identity.application.port.in.PrepareEmailVerificationUseCase;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserCommand;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserUseCase;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailCommand;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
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
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Administracao de contas de ponta a ponta (2.2, 2.4,
 * 2.5, 2.51): papel ADMIN so pelo SUPER_ADMIN, bloqueio
 * derrubando sessoes, perfil e sessoes do proprio
 * usuario, tudo auditado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class AccountAdministrationIntegrationTest {

    private static final String ROOT_EMAIL = "root@fuelfinder.local";
    private static final String ROOT_PASSWORD = "RootSenha2026";
    private static final String PASSWORD = "Senha2026";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_accounts_test")
                    .withUsername("fuelfinder_test")
                    .withPassword("integration-test-only");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("app.identity.super-admin.email", () -> ROOT_EMAIL);
        registry.add("app.identity.super-admin.password", () -> ROOT_PASSWORD);
    }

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

    private String rootToken;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM identity_account_events");
        rootToken = login(ROOT_EMAIL, ROOT_PASSWORD).access();
    }

    @Test
    void shouldLetOnlyTheSuperAdminGrantAndRevokeTheAdminRole() throws Exception {
        Account target = activeUser("Ana Promovida");
        Tokens targetTokens = login(target.email(), PASSWORD);

        // O SUPER_ADMIN acha a conta pelo e-mail.
        mvc.perform(get("/api/v1/admin/users").param("q", target.email().toUpperCase())
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(target.id()))
                .andExpect(jsonPath("$.items[0].roles[0]").value("USER"));

        adminRole(put(roleUrl(target)), rootToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").value(hasItem("ADMIN")));

        // Idempotente: a segunda promocao nao audita de novo.
        adminRole(put(roleUrl(target)), rootToken).andExpect(status().isOk());

        // O papel chega na renovacao do token.
        String adminToken = refresh(targetTokens.refresh());
        mvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        // Um ADMIN comum nao mexe no papel ADMIN de ninguem.
        Account other = activeUser("Outro Usuario");
        adminRole(put(roleUrl(other)), adminToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Rebaixado, perde as sessoes na hora.
        adminRole(delete(roleUrl(target)), rootToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").value(not(hasItem("ADMIN"))));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isUnauthorized());

        assertEquals(List.of("ADMIN_REVOKED", "ADMIN_GRANTED"), events(target));

        // Ninguem altera o SUPER_ADMIN.
        String rootId = JsonPath.read(mvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(delete("/api/v1/admin/users/" + rootId + "/admin-role")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_ACTION_NOT_ALLOWED"));
    }

    @Test
    void shouldNotPromoteAStationManager() throws Exception {
        Account manager = activeUser("Gerente Posto");
        jdbc.update("INSERT INTO identity_user_roles (user_id, role) VALUES (?, 'STATION_MANAGER')",
                UUID.fromString(manager.id()));

        adminRole(put(roleUrl(manager)), rootToken)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_ACCOUNT_STATE"));

        adminRole(put("/api/v1/admin/users/" + UUID.randomUUID() + "/admin-role"), rootToken)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void shouldBlockAndUnblockAccountsWithAudit() throws Exception {
        String adminToken = promotedAdmin();
        Account target = activeUser("Usuario Abusivo");
        Tokens targetTokens = login(target.email(), PASSWORD);

        block(target, adminToken, "{\"reason\": \"OTHER\"}")
                .andExpect(status().isBadRequest());

        block(target, adminToken, "{\"reason\": \"SPAM\", \"note\": \"Comentarios repetidos\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        // Sessoes encerradas na hora; novo login e recusado.
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(targetTokens.access())))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(target.email(), PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));

        block(target, adminToken, "{\"reason\": \"SPAM\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_ACCOUNT_STATE"));

        mvc.perform(get("/api/v1/admin/users").param("status", "BLOCKED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(jsonPath("$.items[*].id").value(hasItem(target.id())));

        mvc.perform(delete("/api/v1/admin/users/" + target.id() + "/block")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        login(target.email(), PASSWORD);

        mvc.perform(get("/api/v1/admin/users/" + target.id() + "/events")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("UNBLOCKED"))
                .andExpect(jsonPath("$[1].action").value("BLOCKED"))
                .andExpect(jsonPath("$[1].reason").value("SPAM"))
                .andExpect(jsonPath("$[1].note").value("Comentarios repetidos"));

        mvc.perform(get("/api/v1/admin/users/" + target.id() + "/events").param("size", "101")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isBadRequest());

        // ADMIN nao bloqueia outro ADMIN nem a si mesmo; usuario comum nem entra.
        String otherAdminToken = promotedAdmin();
        String otherAdminId = JsonPath.read(mvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherAdminToken)))
                .andReturn().getResponse().getContentAsString(), "$.id");
        mvc.perform(post("/api/v1/admin/users/" + otherAdminId + "/block")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"SPAM\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_ACTION_NOT_ALLOWED"));

        String userToken = login(activeUser("Comum").email(), PASSWORD).access();
        block(target, userToken, "{\"reason\": \"SPAM\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void shouldLetUsersRenameThemselvesAndManageTheirSessions() throws Exception {
        Account account = activeUser("Maria Silva");
        Tokens laptop = login(account.email(), PASSWORD);
        Tokens phone = login(account.email(), PASSWORD);

        mvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(laptop.access()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"  Maria Oliveira \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Maria Oliveira"))
                .andExpect(jsonPath("$.email").value(account.email()));

        mvc.perform(patch("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(laptop.access()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/admin/users/" + account.id() + "/events")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(jsonPath("$[0].action").value("NAME_CHANGED"))
                .andExpect(jsonPath("$[0].previousValue").value("Maria Silva"))
                .andExpect(jsonPath("$[0].newValue").value("Maria Oliveira"))
                .andExpect(jsonPath("$[0].actorId").value(account.id()));

        String body = mvc.perform(get("/api/v1/users/me/sessions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(laptop.access())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        List<String> others = JsonPath.read(body, "$[?(@.current == false)].id");
        assertEquals(1, others.size());

        // Encerrar a sessao do celular derruba so ela.
        mvc.perform(delete("/api/v1/users/me/sessions/" + others.get(0))
                        .header(HttpHeaders.AUTHORIZATION, bearer(laptop.access())))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(phone.access())))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(laptop.access())))
                .andExpect(status().isOk());

        // Sessao de outra pessoa: 404, sem revelar que existe.
        String strangerSession = JsonPath.read(mvc.perform(get("/api/v1/users/me/sessions")
                        .header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andReturn().getResponse().getContentAsString(), "$[0].id");
        mvc.perform(delete("/api/v1/users/me/sessions/" + strangerSession)
                        .header(HttpHeaders.AUTHORIZATION, bearer(laptop.access())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(rootToken)))
                .andExpect(status().isOk());
    }

    private String promotedAdmin() throws Exception {
        Account account = activeUser("Admin Teste");
        adminRole(put(roleUrl(account)), rootToken).andExpect(status().isOk());
        return login(account.email(), PASSWORD).access();
    }

    private ResultActions adminRole(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String token
    ) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private ResultActions block(Account target, String token, String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/users/" + target.id() + "/block")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private List<String> events(Account account) {
        return jdbc.queryForList(
                "SELECT action FROM identity_account_events WHERE user_id = ? ORDER BY occurred_at DESC",
                String.class,
                UUID.fromString(account.id())
        );
    }

    private static String roleUrl(Account account) {
        return "/api/v1/admin/users/" + account.id() + "/admin-role";
    }

    private Account activeUser(String name) {
        String email = "conta-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(new RegisterLocalUserCommand(name, Email.of(email), PASSWORD));
        verification.execute(new VerifyEmailCommand(preparation.execute(userId).orElseThrow().token()));
        return new Account(userId.value().toString(), email);
    }

    private Tokens login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return new Tokens(JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.refreshToken"));
    }

    private String refresh(String refreshToken) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"%s\"}".formatted(refreshToken)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.accessToken");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private record Account(String id, String email) {
    }

    private record Tokens(String access, String refresh) {
    }
}
