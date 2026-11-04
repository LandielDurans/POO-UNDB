package br.com.fuelfinder.station;

import br.com.fuelfinder.identity.application.port.in.PrepareEmailVerificationUseCase;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserCommand;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserUseCase;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailCommand;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;
import br.com.fuelfinder.station.application.exception.StationConcurrentModificationException;
import br.com.fuelfinder.station.application.port.out.StationRepository;
import br.com.fuelfinder.station.domain.model.Station;
import br.com.fuelfinder.station.domain.valueobject.StationId;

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

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Postos de ponta a ponta: HTTP, seguranca por papel,
 * PostGIS e auditoria, com PostgreSQL/PostGIS real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class StationApiIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@fuelfinder.local";
    private static final String ADMIN_PASSWORD = "AdminSenha2026";
    private static final String PASSWORD = "Senha2026";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_station_test")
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
    private StationRepository repository;

    @Autowired
    private RegisterLocalUserUseCase registration;

    @Autowired
    private PrepareEmailVerificationUseCase preparation;

    @Autowired
    private VerifyEmailUseCase verification;

    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM station_audit_events");
        jdbc.update("DELETE FROM station_stations");

        adminToken = login(ADMIN_EMAIL, ADMIN_PASSWORD);
        userToken = login(activeUser(), PASSWORD);
    }

    @Test
    void shouldLetAdminRegisterAndVisitorsFindStation() throws Exception {
        String id = register(station(
                "Posto São José", "11.222.333/0001-81", "-2.5307", "-44.3068", "Ipiranga"
        ));

        // Visitante, sem token: busca sem acento e sem caixa.
        mvc.perform(get("/api/v1/stations").param("q", "SAO jose"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(id))
                .andExpect(jsonPath("$.items[0].cnpj").value("11.222.333/0001-81"))
                .andExpect(jsonPath("$.items[0].brand").value("Ipiranga"))
                .andExpect(jsonPath("$.items[0].location.latitude").value(-2.5307))
                .andExpect(jsonPath("$.items[0].operatingStatus").value("OPEN"))
                .andExpect(jsonPath("$.items[0].distanceMeters").value(nullValue()));

        mvc.perform(get("/api/v1/stations").param("q", "centro"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        mvc.perform(get("/api/v1/stations/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Posto São José"));

        assertEquals(List.of("CREATED"), auditActions(id));
    }

    @Test
    void shouldFindNearbyStationsNearestFirstForLoggedUsers() throws Exception {
        String litoraneo = register(station("Posto Litoraneo", "11.222.333/0001-81", "-2.4945", "-44.2470", null));
        register(station("Posto Sao Francisco", "12.ABC.345/01DE-35", "-2.5160", "-44.2950", null));
        String cohama = register(station("Posto Cohama", "45.723.174/0001-10", "-2.5290", "-44.2250", null));

        // Visitante nao usa localizacao (especificacao 2.13).
        mvc.perform(nearby("-2.4950", "-44.2480", "5"))
                .andExpect(status().isUnauthorized());

        mvc.perform(nearby("-2.4950", "-44.2480", "5")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", contains(litoraneo, cohama)))
                .andExpect(jsonPath("$[0].distanceMeters").value(closeTo(124.0, 3.0), Double.class))
                .andExpect(jsonPath("$[1].distanceMeters").value(closeTo(4563.0, 46.0), Double.class));

        mvc.perform(nearby("-2.4950", "-44.2480", "51")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRestrictAdministrationToAdmins() throws Exception {
        mvc.perform(post("/api/v1/admin/stations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(station("Posto X", "11.222.333/0001-81", "-2.5", "-44.3", null)))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/admin/stations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(station("Posto X", "11.222.333/0001-81", "-2.5", "-44.3", null)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mvc.perform(get("/api/v1/admin/stations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(userToken)))
                .andExpect(status().isForbidden());

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM station_stations", Integer.class));
    }

    @Test
    void shouldRejectInvalidOrDuplicateCnpj() throws Exception {
        register(station("Posto A", "11.222.333/0001-81", "-2.5", "-44.3", null));

        adminPost("/api/v1/admin/stations", station("Posto B", "11222333000181", "-2.6", "-44.3", null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CNPJ_ALREADY_REGISTERED"));

        adminPost("/api/v1/admin/stations", station("Posto C", "11.222.333/0001-82", "-2.6", "-44.3", null))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldCloseReopenAndInactivateWithAudit() throws Exception {
        String id = register(station("Posto Centro", "11.222.333/0001-81", "-2.53", "-44.30", null));

        adminPost("/api/v1/admin/stations/" + id + "/temporary-closure", """
                {"reason": "Manutencao das bombas"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operatingStatus").value("TEMPORARILY_CLOSED"))
                .andExpect(jsonPath("$.temporaryClosure.reason").value("Manutencao das bombas"));

        adminPost("/api/v1/admin/stations/" + id + "/temporary-closure", """
                {"reason": "De novo"}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATION_STATE"));

        mvc.perform(delete("/api/v1/admin/stations/" + id + "/temporary-closure")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operatingStatus").value("OPEN"));

        adminPost("/api/v1/admin/stations/" + id + "/inactivation", """
                {"reason": "PERMANENTLY_CLOSED"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"))
                .andExpect(jsonPath("$.inactivation.reason").value("PERMANENTLY_CLOSED"));

        // Inativo some da busca publica, mas continua para o ADMIN.
        mvc.perform(get("/api/v1/stations/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
        mvc.perform(get("/api/v1/stations"))
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/v1/admin/stations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk());

        assertEquals(
                List.of("CREATED", "TEMPORARILY_CLOSED", "REOPENED", "INACTIVATED"),
                auditActions(id)
        );

        // Com o anterior inativo, o CNPJ pode ser cadastrado de novo.
        register(station("Posto Centro Novo", "11.222.333/0001-81", "-2.53", "-44.30", null));
    }

    @Test
    void shouldUpdateStructuralData() throws Exception {
        String id = register(station("Posto Antigo", "11.222.333/0001-81", "-2.53", "-44.30", null));

        mvc.perform(put("/api/v1/admin/stations/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Posto Novo", "cnpj": "11.222.333/0001-81",
                                 "brand": "Shell", "street": "Rua Nova, 2", "city": "Sao Luis",
                                 "state": "MA", "latitude": -2.54, "longitude": -44.31,
                                 "openingHours": {"alwaysOpen": false, "opensAt": "18:00",
                                                  "closesAt": "02:00"}}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Posto Novo"))
                .andExpect(jsonPath("$.openingHours.alwaysOpen").value(false))
                .andExpect(jsonPath("$.location.latitude").value(-2.54));

        assertEquals(List.of("CREATED", "UPDATED"), auditActions(id));
    }

    @Test
    void shouldRejectStaleUpdate() throws Exception {
        String id = register(station("Posto Corrida", "11.222.333/0001-81", "-2.53", "-44.30", null));

        Station first = repository.findById(StationId.from(UUID.fromString(id))).orElseThrow();
        Station second = repository.findById(first.getId()).orElseThrow();

        first.closeTemporarily("Primeiro", first.getUpdatedAt().plusSeconds(1));
        repository.update(first, audit(first));

        second.closeTemporarily("Segundo", second.getUpdatedAt().plusSeconds(1));

        assertThrows(
                StationConcurrentModificationException.class,
                () -> repository.update(second, audit(second))
        );
    }

    @Test
    void shouldValidateStationPayload() throws Exception {
        adminPost("/api/v1/admin/stations", """
                {"name": "Posto", "cnpj": "11.222.333/0001-81", "street": "Rua", "city": "Sao Luis",
                 "state": "XX", "latitude": -2.5, "longitude": -44.3,
                 "openingHours": {"alwaysOpen": true}}
                """)
                .andExpect(status().isBadRequest());

        adminPost("/api/v1/admin/stations", """
                {"name": "Posto", "cnpj": "11.222.333/0001-81", "street": "Rua", "city": "Sao Luis",
                 "state": "MA", "latitude": -2.5, "longitude": -44.3,
                 "openingHours": {"alwaysOpen": false, "opensAt": "08:00"}}
                """)
                .andExpect(status().isBadRequest());

        adminPost("/api/v1/admin/stations", """
                {"name": "Posto", "cnpj": "11.222.333/0001-81", "street": "Rua", "city": "Sao Luis",
                 "state": "MA", "latitude": -95, "longitude": -44.3,
                 "openingHours": {"alwaysOpen": true}}
                """)
                .andExpect(status().isBadRequest());

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM station_stations", Integer.class));
    }

    private String register(String body) throws Exception {
        String response = adminPost("/api/v1/admin/stations", body)
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(response, "$.id");
    }

    private ResultActions adminPost(String path, String body) throws Exception {
        return mvc.perform(post(path)
                .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder nearby(
            String latitude, String longitude, String radiusKm
    ) {
        return get("/api/v1/stations/nearby")
                .param("latitude", latitude)
                .param("longitude", longitude)
                .param("radiusKm", radiusKm);
    }

    private static String station(
            String name, String cnpj, String latitude, String longitude, String brand
    ) {
        return """
                {"name": "%s", "cnpj": "%s", "brand": %s,
                 "street": "Rua do Centro, 100", "city": "Sao Luis", "state": "MA",
                 "latitude": %s, "longitude": %s,
                 "openingHours": {"alwaysOpen": true}}
                """.formatted(
                name, cnpj, brand == null ? "null" : "\"" + brand + "\"", latitude, longitude
        );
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

    private static br.com.fuelfinder.station.application.model.StationAuditEntry audit(Station station) {
        return new br.com.fuelfinder.station.application.model.StationAuditEntry(
                station.getId(),
                br.com.fuelfinder.station.application.model.StationAuditEntry.Action.TEMPORARILY_CLOSED,
                UUID.randomUUID(),
                null,
                station.getUpdatedAt()
        );
    }

    private String activeUser() {
        String email = "station-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(
                new RegisterLocalUserCommand("Maria Silva", Email.of(email), PASSWORD)
        );
        verification.execute(new VerifyEmailCommand(
                preparation.execute(userId).orElseThrow().token()
        ));
        return email;
    }

    private String login(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.accessToken");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
