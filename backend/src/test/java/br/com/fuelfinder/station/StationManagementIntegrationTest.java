package br.com.fuelfinder.station;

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

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Vinculo de gerentes de ponta a ponta (2.6 a 2.8, 2.42):
 * papel no token, sessoes revogadas na troca, um posto
 * por gerente e o gerente operando so a propria unidade.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class StationManagementIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@fuelfinder.local";
    private static final String ADMIN_PASSWORD = "AdminSenha2026";
    private static final String PASSWORD = "Senha2026";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_manager_test")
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
        registry.add("app.identity.super-admin.email", () -> ADMIN_EMAIL);
        registry.add("app.identity.super-admin.password", () -> ADMIN_PASSWORD);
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

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM fuel_audit_events");
        jdbc.update("DELETE FROM fuel_price_history");
        jdbc.update("DELETE FROM fuel_station_fuels");
        jdbc.update("DELETE FROM station_managers");
        jdbc.update("DELETE FROM station_audit_events");
        jdbc.update("DELETE FROM station_stations");

        adminToken = login(ADMIN_EMAIL, ADMIN_PASSWORD).access();
    }

    @Test
    void shouldLinkManagerWhoThenOperatesOnlyTheirStation() throws Exception {
        String station = register("11.222.333/0001-81");
        register("12.ABC.345/01DE-35");
        String manager = activeUser();
        Tokens before = login(manager, PASSWORD);

        assign(station, "{\"email\": \"%s\"}".formatted(manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(manager))
                .andExpect(jsonPath("$.name").value("Maria Silva"));

        // O token antigo ainda nao tem o papel; a renovacao
        // rele os papeis.
        managerGet(before.access()).andExpect(status().isForbidden());
        String token = refresh(before.refresh());

        managerGet(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(station));

        mvc.perform(post("/api/v1/manager/station/temporary-closure")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Falta de energia\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operatingStatus").value("TEMPORARILY_CLOSED"));

        mvc.perform(delete("/api/v1/manager/station/temporary-closure")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operatingStatus").value("OPEN"));

        assertEquals(
                List.of("CREATED", "MANAGER_ASSIGNED", "TEMPORARILY_CLOSED", "REOPENED"),
                auditActions(station)
        );

        // O gerente consulta a auditoria da propria unidade (2.55).
        mvc.perform(get("/api/v1/manager/station/audit")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("REOPENED"))
                .andExpect(jsonPath("$[1].action").value("TEMPORARILY_CLOSED"))
                .andExpect(jsonPath("$[1].details").value("Falta de energia"))
                .andExpect(jsonPath("$[3].action").value("CREATED"));

        mvc.perform(get("/api/v1/manager/station/audit").param("size", "101")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isBadRequest());

        // A identidade do gerente nao e publica (2.7).
        mvc.perform(get("/api/v1/stations/" + station))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(manager))));

        // Usuario comum nao entra nas rotas de gerente.
        managerGet(login(activeUser(), PASSWORD).access())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        // Nem altera vinculos: e coisa de ADMIN.
        mvc.perform(put("/api/v1/admin/stations/" + station + "/manager")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\"}".formatted(manager)))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReplaceManagerAndEndThePreviousSessions() throws Exception {
        String station = register("11.222.333/0001-81");
        String first = activeUser();
        String second = activeUser();

        assign(station, "{\"email\": \"%s\"}".formatted(first)).andExpect(status().isOk());
        String firstToken = login(first, PASSWORD).access();
        managerGet(firstToken).andExpect(status().isOk());

        // Substituir exige o motivo da saida do atual.
        assign(station, "{\"email\": \"%s\"}".formatted(second))
                .andExpect(status().isBadRequest());

        assign(station, """
                {"email": "%s", "reason": "DISMISSED", "note": "Desligado em 04/11"}
                """.formatted(second))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(second));

        // O antigo perde as sessoes na hora e, ao entrar
        // de novo, nao tem mais o papel.
        managerGet(firstToken).andExpect(status().isUnauthorized());
        managerGet(login(first, PASSWORD).access()).andExpect(status().isForbidden());
        managerGet(login(second, PASSWORD).access()).andExpect(status().isOk());

        assertEquals(List.of("CREATED", "MANAGER_ASSIGNED", "MANAGER_REPLACED"), auditActions(station));
        assertEquals(
                List.of("DISMISSED", "ACTIVE"),
                jdbc.queryForList(
                        """
                        SELECT COALESCE(end_reason, 'ACTIVE') FROM station_managers
                        WHERE station_id = ? ORDER BY assigned_at, ended_at NULLS LAST
                        """,
                        String.class,
                        UUID.fromString(station)
                )
        );
    }

    @Test
    void shouldAcceptOnlyEligibleAccountsOnePerStation() throws Exception {
        String first = register("11.222.333/0001-81");
        String second = register("12.ABC.345/01DE-35");
        String manager = activeUser();

        assign(first, "{\"email\": \"%s\"}".formatted(manager)).andExpect(status().isOk());

        assign(second, "{\"email\": \"%s\"}".formatted(manager))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USER_ALREADY_MANAGES_STATION"));

        assign(second, "{\"email\": \"%s\"}".formatted(ADMIN_EMAIL))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_MANAGER_ACCOUNT"));

        assign(second, "{\"email\": \"ninguem@example.com\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        assign(second, "{\"email\": \"nao-e-email\"}").andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/admin/stations/" + second + "/manager")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_MANAGER_NOT_FOUND"));
    }

    @Test
    void shouldRemoveManagerAndEndTheLinkWhenTheStationIsInactivated() throws Exception {
        String station = register("11.222.333/0001-81");
        String manager = activeUser();

        assign(station, "{\"email\": \"%s\"}".formatted(manager)).andExpect(status().isOk());
        String token = login(manager, PASSWORD).access();

        removal(station, "{\"reason\": \"OTHER\"}").andExpect(status().isBadRequest());
        removal(station, "{\"reason\": \"REPLACED\"}").andExpect(status().isBadRequest());
        removal(station, "{\"reason\": \"FIRED\"}").andExpect(status().isNoContent());

        managerGet(token).andExpect(status().isUnauthorized());
        removal(station, "{\"reason\": \"FIRED\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_MANAGER_NOT_FOUND"));

        // Vinculado de novo; a inativacao encerra o vinculo
        // e o papel, sem passo extra do ADMIN.
        assign(station, "{\"email\": \"%s\"}".formatted(manager)).andExpect(status().isOk());
        token = login(manager, PASSWORD).access();

        mvc.perform(post("/api/v1/admin/stations/" + station + "/inactivation")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"PERMANENTLY_CLOSED\"}"))
                .andExpect(status().isOk());

        managerGet(token).andExpect(status().isUnauthorized());
        assertEquals(
                List.of("FIRED", "STATION_INACTIVATED"),
                jdbc.queryForList(
                        "SELECT end_reason FROM station_managers WHERE station_id = ? ORDER BY assigned_at",
                        String.class,
                        UUID.fromString(station)
                )
        );
        assertEquals(0, jdbc.queryForObject(
                """
                SELECT COUNT(*) FROM identity_user_roles r
                JOIN identity_users u ON u.id = r.user_id
                WHERE u.email = ? AND r.role = 'STATION_MANAGER'
                """,
                Integer.class,
                manager
        ));

        assign(station, "{\"email\": \"%s\"}".formatted(manager))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATION_STATE"));
    }

    private ResultActions assign(String station, String body) throws Exception {
        return mvc.perform(put("/api/v1/admin/stations/" + station + "/manager")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions removal(String station, String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/stations/" + station + "/manager/removal")
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions managerGet(String token) throws Exception {
        return mvc.perform(get("/api/v1/manager/station")
                .header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private String register(String cnpj) throws Exception {
        String response = mvc.perform(post("/api/v1/admin/stations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Posto Fixture", "cnpj": "%s",
                                 "street": "Rua do Centro, 100", "city": "Sao Luis", "state": "MA",
                                 "latitude": -2.5307, "longitude": -44.3068,
                                 "openingHours": {"alwaysOpen": true}}
                                """.formatted(cnpj)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(response, "$.id");
    }

    private List<String> auditActions(String stationId) {
        return jdbc.queryForList(
                """
                SELECT action FROM station_audit_events
                WHERE station_id = ? ORDER BY occurred_at, action
                """,
                String.class,
                UUID.fromString(stationId)
        );
    }

    private String activeUser() {
        String email = "manager-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(
                new RegisterLocalUserCommand("Maria Silva", Email.of(email), PASSWORD)
        );
        verification.execute(new VerifyEmailCommand(
                preparation.execute(userId).orElseThrow().token()
        ));
        return email;
    }

    private Tokens login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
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

    private record Tokens(String access, String refresh) {
    }
}
