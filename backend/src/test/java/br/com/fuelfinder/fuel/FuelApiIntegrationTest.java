package br.com.fuelfinder.fuel;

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

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Precos e disponibilidade de ponta a ponta (2.18 a
 * 2.24, 2.30): gerente publicando, plausibilidade com
 * confirmacao, visitante consultando, PostgreSQL real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class FuelApiIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@fuelfinder.local";
    private static final String ADMIN_PASSWORD = "AdminSenha2026";
    private static final String PASSWORD = "Senha2026";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_fuel_test")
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
    private String station;
    private String managerToken;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM fuel_audit_events");
        jdbc.update("DELETE FROM fuel_price_history");
        jdbc.update("DELETE FROM fuel_station_fuels");
        jdbc.update("DELETE FROM station_managers");
        jdbc.update("DELETE FROM station_audit_events");
        jdbc.update("DELETE FROM station_stations");

        adminToken = login(ADMIN_EMAIL, ADMIN_PASSWORD);
        station = register("11.222.333/0001-81", "São Luís");

        String manager = activeUser();
        mvc.perform(put("/api/v1/admin/stations/" + station + "/manager")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\"}".formatted(manager)))
                .andExpect(status().isOk());

        managerToken = login(manager, PASSWORD);
    }

    @Test
    void shouldPublishPricesAndShowTheMenuToVisitors() throws Exception {
        // Primeiro preco, sem historico nem outros postos:
        // publicado sem referencia.
        publish("REGULAR_GASOLINE", "{\"price\": 5.899}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuel.price").value(5.899))
                .andExpect(jsonPath("$.plausibility").value(nullValue()));

        publish("REGULAR_GASOLINE", """
                {"price": 6.099, "justification": "PENDING_OPERATIONAL_UPDATE"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plausibility.referenceSource").value("STATION_HISTORY"))
                .andExpect(jsonPath("$.plausibility.reference").value(5.899))
                .andExpect(jsonPath("$.plausibility.deviationPercent").value(3.39))
                .andExpect(jsonPath("$.plausibility.outlierConfirmed").value(false));

        mvc.perform(get("/api/v1/stations/" + station + "/fuels"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuels", hasSize(1)))
                .andExpect(jsonPath("$.fuels[0].fuel").value("REGULAR_GASOLINE"))
                .andExpect(jsonPath("$.fuels[0].price").value(6.099))
                .andExpect(jsonPath("$.fuels[0].stale").value(false))
                .andExpect(jsonPath("$.fuels[0].available").value(true));

        mvc.perform(get("/api/v1/stations/" + station + "/fuels/REGULAR_GASOLINE/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days").value(30))
                .andExpect(jsonPath("$.points", hasSize(2)))
                .andExpect(jsonPath("$.points[0].price").value(5.899))
                .andExpect(jsonPath("$.points[0].previousPrice").value(nullValue()))
                .andExpect(jsonPath("$.points[1].previousPrice").value(5.899));

        assertEquals(
                List.of("PENDING_OPERATIONAL_UPDATE"),
                jdbc.queryForList(
                        "SELECT justification FROM fuel_price_history WHERE justification IS NOT NULL",
                        String.class
                )
        );
    }

    @Test
    void shouldRequireExplicitConfirmationOutsideThePlausibleRange() throws Exception {
        publish("REGULAR_GASOLINE", "{\"price\": 5.899}").andExpect(status().isOk());

        // 9,99 esta 69% acima da media do posto.
        publish("REGULAR_GASOLINE", "{\"price\": 9.99}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PRICE_OUT_OF_RANGE"))
                .andExpect(jsonPath("$.reference").value(5.899))
                .andExpect(jsonPath("$.referenceSource").value("STATION_HISTORY"))
                .andExpect(jsonPath("$.deviationPercent").value(69.35))
                .andExpect(jsonPath("$.maxDeviationPercent").value(35.0));

        // Nada publicado.
        mvc.perform(get("/api/v1/stations/" + station + "/fuels"))
                .andExpect(jsonPath("$.fuels[0].price").value(5.899));

        publish("REGULAR_GASOLINE", "{\"price\": 9.99, \"confirmOutlier\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuel.price").value(9.99))
                .andExpect(jsonPath("$.plausibility.outlierConfirmed").value(true));

        assertEquals(List.of("OUTLIER_FLAGGED", "OUTLIER_CONFIRMED"), fuelAudit());

        mvc.perform(get("/api/v1/manager/station/fuels/audit")
                        .header(HttpHeaders.AUTHORIZATION, bearer(managerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].action").value("OUTLIER_CONFIRMED"))
                .andExpect(jsonPath("$[1].action").value("OUTLIER_FLAGGED"))
                .andExpect(jsonPath("$[1].fuel").value("REGULAR_GASOLINE"));
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT outlier_confirmed FROM fuel_price_history WHERE new_price = 9.99",
                Boolean.class
        ));
    }

    @Test
    void shouldUseTheCityAverageWithoutRecentStationHistory() throws Exception {
        String neighbor = register("12.ABC.345/01DE-35", "SAO LUIS");
        String elsewhere = register("45.997.418/0001-53", "Imperatriz");
        priceAt(neighbor, "DIESEL", "6.000", Instant.now());
        priceAt(elsewhere, "DIESEL", "3.000", Instant.now());

        // So a cidade conta (sem acento nem caixa): 9,00 e
        // 50% acima de 6,00; Imperatriz fica fora.
        publish("DIESEL", "{\"price\": 9.00}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.referenceSource").value("CITY_AVERAGE"))
                .andExpect(jsonPath("$.reference").value(6.0));

        publish("DIESEL", "{\"price\": 6.50}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plausibility.referenceSource").value("CITY_AVERAGE"));

        // Preco do vizinho com mais de 7 dias nao serve de referencia.
        priceAt(neighbor, "ETHANOL", "4.000", Instant.now().minus(Duration.ofDays(8)));
        publish("ETHANOL", "{\"price\": 9.00}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plausibility").value(nullValue()));
    }

    @Test
    void shouldTrackAvailabilityAndEstimateLiters() throws Exception {
        publish("ETHANOL", "{\"price\": 5.80}").andExpect(status().isOk());

        estimate("ETHANOL", "100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liters").value(17.24))
                .andExpect(jsonPath("$.price").value(5.8))
                .andExpect(jsonPath("$.stalePrice").value(false))
                .andExpect(jsonPath("$.warning").value(nullValue()));

        availability(post("/api/v1/manager/station/fuels/ETHANOL/unavailability"), """
                {"reason": "TEMPORARY_SHORTAGE", "note": "Caminhao atrasado"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.unavailability.reason").value("TEMPORARY_SHORTAGE"));

        // Indisponivel: o preco continua no cardapio, mas nao
        // entra no calculo (2.18).
        mvc.perform(get("/api/v1/stations/" + station + "/fuels"))
                .andExpect(jsonPath("$.fuels[0].price").value(5.8))
                .andExpect(jsonPath("$.fuels[0].available").value(false))
                .andExpect(jsonPath("$.fuels[0].unavailability.note").value("Caminhao atrasado"));

        estimate("ETHANOL", "100")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FUEL_UNAVAILABLE"));

        availability(post("/api/v1/manager/station/fuels/ETHANOL/unavailability"),
                "{\"reason\": \"MAINTENANCE\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_FUEL_STATE"));

        availability(delete("/api/v1/manager/station/fuels/ETHANOL/unavailability"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        assertEquals(List.of("MARKED_UNAVAILABLE", "REACTIVATED"), fuelAudit());

        // Sem preco publicado: nao ha o que calcular nem marcar.
        estimate("DIESEL_S10", "50")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FUEL_NOT_OFFERED"));
        availability(post("/api/v1/manager/station/fuels/DIESEL_S10/unavailability"),
                "{\"reason\": \"MAINTENANCE\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldWarnAboutPricesWithoutUpdateForFifteenDays() throws Exception {
        publish("ETHANOL", "{\"price\": 5.80}").andExpect(status().isOk());
        jdbc.update(
                "UPDATE fuel_station_fuels SET price_updated_at = ? WHERE station_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(15))),
                UUID.fromString(station)
        );

        mvc.perform(get("/api/v1/stations/" + station + "/fuels"))
                .andExpect(jsonPath("$.fuels[0].stale").value(true));

        // O calculo continua, com aviso (2.24).
        estimate("ETHANOL", "100")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liters").value(17.24))
                .andExpect(jsonPath("$.stalePrice").value(true))
                .andExpect(jsonPath("$.warning").isNotEmpty());

        // Publicar de novo o mesmo preco confirma que ele vale.
        publish("ETHANOL", "{\"price\": 5.80}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuel.stale").value(false));
    }

    @Test
    void shouldProtectManagerRoutesAndValidateInput() throws Exception {
        mvc.perform(put("/api/v1/manager/station/fuels/ETHANOL/price")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 5.80}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(put("/api/v1/manager/station/fuels/ETHANOL/price")
                        .header(HttpHeaders.AUTHORIZATION, bearer(login(activeUser(), PASSWORD)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\": 5.80}"))
                .andExpect(status().isForbidden());

        publish("ETHANOL", "{\"price\": 0}").andExpect(status().isBadRequest());
        publish("ETHANOL", "{\"price\": 5.8999}").andExpect(status().isBadRequest());
        publish("ETHANOL", "{\"price\": 100}").andExpect(status().isBadRequest());
        publish("ETHANOL", "{\"price\": 5.80, \"justification\": \"OTHER\"}")
                .andExpect(status().isBadRequest());
        publish("QUEROSENE", "{\"price\": 5.80}").andExpect(status().isBadRequest());

        publish("ETHANOL", "{\"price\": 5.80}").andExpect(status().isOk());
        estimate("ETHANOL", "0").andExpect(status().isBadRequest());
        estimate("ETHANOL", "10.001").andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/stations/" + station + "/fuels/ETHANOL/history").param("days", "0"))
                .andExpect(status().isBadRequest());

        // Posto inativo some das consultas publicas.
        mvc.perform(post("/api/v1/admin/stations/" + station + "/inactivation")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"PERMANENTLY_CLOSED\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/stations/" + station + "/fuels"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
    }

    private ResultActions publish(String fuel, String body) throws Exception {
        return mvc.perform(put("/api/v1/manager/station/fuels/" + fuel + "/price")
                .header(HttpHeaders.AUTHORIZATION, bearer(managerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions availability(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String body
    ) throws Exception {
        request.header(HttpHeaders.AUTHORIZATION, bearer(managerToken));

        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }

        return mvc.perform(request);
    }

    private ResultActions estimate(String fuel, String amount) throws Exception {
        return mvc.perform(get("/api/v1/stations/" + station + "/fuels/" + fuel + "/estimate")
                .param("amount", amount));
    }

    // Preco de outro posto, gravado direto: o teste so tem
    // um gerente.
    private void priceAt(String stationId, String fuel, String price, Instant at) {
        jdbc.update(
                """
                INSERT INTO fuel_station_fuels
                    (station_id, fuel, price, price_updated_at, available, version)
                VALUES (?, ?, ?::numeric, ?, TRUE, 0)
                """,
                UUID.fromString(stationId),
                fuel,
                price,
                Timestamp.from(at)
        );
    }

    private List<String> fuelAudit() {
        return jdbc.queryForList(
                "SELECT action FROM fuel_audit_events ORDER BY occurred_at, action",
                String.class
        );
    }

    private String register(String cnpj, String city) throws Exception {
        String response = mvc.perform(post("/api/v1/admin/stations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Posto Fixture", "cnpj": "%s",
                                 "street": "Rua do Centro, 100", "city": "%s", "state": "MA",
                                 "latitude": -2.5307, "longitude": -44.3068,
                                 "openingHours": {"alwaysOpen": true}}
                                """.formatted(cnpj, city)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(response, "$.id");
    }

    private String activeUser() {
        String email = "fuel-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(
                new RegisterLocalUserCommand("Joao Souza", Email.of(email), PASSWORD)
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
