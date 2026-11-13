package br.com.fuelfinder.ranking;

import br.com.fuelfinder.identity.application.port.in.PrepareEmailVerificationUseCase;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserCommand;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserUseCase;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailCommand;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.StationDetailsCommand;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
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

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Ranking de ponta a ponta (2.31 a 2.33): postos reais
 * no PostGIS, precos do modulo de combustiveis e o
 * usuario logado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class RankingApiIntegrationTest {

    private static final String PASSWORD = "Senha2026";

    // Usuario e postos na mesma latitude: ~556 m, ~1112 m e ~1668 m.
    private static final String LATITUDE = "-2.5300";
    private static final String LONGITUDE = "-44.3000";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_ranking_test")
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
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ManageStationsUseCase stations;

    @Autowired
    private RegisterLocalUserUseCase registration;

    @Autowired
    private PrepareEmailVerificationUseCase preparation;

    @Autowired
    private VerifyEmailUseCase verification;

    private String token;
    private String near;
    private String middle;
    private String far;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM fuel_audit_events");
        jdbc.update("DELETE FROM fuel_price_history");
        jdbc.update("DELETE FROM fuel_station_fuels");
        jdbc.update("DELETE FROM station_managers");
        jdbc.update("DELETE FROM station_audit_events");
        jdbc.update("DELETE FROM station_stations");

        // Perto e caro; no meio, com gasolina e etanol; longe e
        // barato, com o diesel indisponivel.
        near = station("Posto Perto", "11.222.333/0001-81", -44.2950);
        middle = station("Posto Meio", "12.345.678/0001-95", -44.2900);
        far = station("Posto Longe", "98.765.432/0001-98", -44.2850);
        // Fora do raio de 5 km.
        station("Posto Distante", "45.612.378/0001-84", -44.1000);

        price(near, "REGULAR_GASOLINE", "6.20", true);
        price(middle, "REGULAR_GASOLINE", "5.80", true);
        price(middle, "ETHANOL", "4.10", true);
        price(far, "REGULAR_GASOLINE", "5.50", true);
        price(far, "DIESEL", "6.00", false);

        token = login(activeUser());
    }

    @Test
    void shouldRankCheapestForAChosenFuel() throws Exception {
        rank("CHEAPEST", "REGULAR_GASOLINE")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.criterion").value("CHEAPEST"))
                .andExpect(jsonPath("$.fuel").value("REGULAR_GASOLINE"))
                .andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[0].station.id").value(far))
                .andExpect(jsonPath("$.items[0].position").value(1))
                .andExpect(jsonPath("$.items[0].price").value(5.5))
                .andExpect(jsonPath("$.items[1].station.id").value(middle))
                .andExpect(jsonPath("$.items[2].station.id").value(near))
                .andExpect(jsonPath("$.items[0].score").value(nullValue()));
    }

    @Test
    void shouldRankNearestByDistance() throws Exception {
        rank("NEAREST", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].station.id").value(near))
                .andExpect(jsonPath("$.items[0].distanceMeters").value(closeTo(556.0, 5.0), Double.class))
                .andExpect(jsonPath("$.items[1].station.id").value(middle))
                .andExpect(jsonPath("$.items[2].station.id").value(far));
    }

    @Test
    void shouldPreferCompletePriceInformationForBestValue() throws Exception {
        // Sem filtro: indices contra a media da regiao. O do meio
        // informa os dois combustiveis vendidos na regiao e supera
        // o mais barato, que so tem gasolina.
        rank("BEST_VALUE", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fuel").value(nullValue()))
                .andExpect(jsonPath("$.items[0].station.id").value(middle))
                .andExpect(jsonPath("$.items[0].priceInfo").value("COMPLETE"))
                .andExpect(jsonPath("$.items[0].score").value(closeTo(52.4, 0.3)))
                .andExpect(jsonPath("$.items[1].station.id").value(far))
                .andExpect(jsonPath("$.items[1].priceInfo").value("PARTIAL"))
                .andExpect(jsonPath("$.items[1].relativePrice").value(closeTo(0.943, 0.001)))
                .andExpect(jsonPath("$.items[1].score").value(closeTo(51.0, 0.3)))
                .andExpect(jsonPath("$.items[2].station.id").value(near))
                .andExpect(jsonPath("$.items[0].averageRating").value(nullValue()));
    }

    @Test
    void shouldTreatUnavailableFuelAsMissing() throws Exception {
        // Diesel so existe no posto longe, e indisponivel (2.18).
        rank("CHEAPEST", "DIESEL")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].priceInfo", everyItem(is("MISSING"))))
                .andExpect(jsonPath("$.items[2].station.id").value(far))
                .andExpect(jsonPath("$.items[2].prices[1].fuel").value("DIESEL"))
                .andExpect(jsonPath("$.items[2].prices[1].available").value(false));
    }

    @Test
    void shouldNotPenalizeStalePricesAndSinkClosedStations() throws Exception {
        // Gasolina do posto longe sem atualizacao ha 30 dias:
        // continua o mais barato, so com o aviso (2.33).
        jdbc.update(
                "UPDATE fuel_station_fuels SET price_updated_at = ? WHERE station_id = ? AND fuel = 'REGULAR_GASOLINE'",
                Timestamp.from(Instant.now().minus(Duration.ofDays(30))),
                UUID.fromString(far)
        );

        rank("CHEAPEST", "REGULAR_GASOLINE")
                .andExpect(jsonPath("$.items[0].station.id").value(far))
                .andExpect(jsonPath("$.items[0].prices[0].fuel").value("REGULAR_GASOLINE"))
                .andExpect(jsonPath("$.items[0].prices[0].stale").value(true));

        stations.closeTemporarily(StationId.from(UUID.fromString(far)), "Manutencao", UUID.randomUUID());

        rank("CHEAPEST", "REGULAR_GASOLINE")
                .andExpect(jsonPath("$.items[0].station.id").value(middle))
                .andExpect(jsonPath("$.items[2].station.id").value(far))
                .andExpect(jsonPath("$.items[2].station.operatingStatus").value("TEMPORARILY_CLOSED"));
    }

    @Test
    void shouldRequireLoginAndValidateParameters() throws Exception {
        mvc.perform(get("/api/v1/rankings").param("latitude", LATITUDE).param("longitude", LONGITUDE))
                .andExpect(status().isUnauthorized());

        rank("CHEAPEST", "QUEROSENE").andExpect(status().isBadRequest());
        rank("MAIS_BARATO", null).andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/rankings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("latitude", LATITUDE)
                        .param("longitude", LONGITUDE)
                        .param("radiusKm", "60"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/rankings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .param("latitude", "95")
                        .param("longitude", LONGITUDE))
                .andExpect(status().isBadRequest());
    }

    private ResultActions rank(String criterion, String fuel) throws Exception {
        var request = get("/api/v1/rankings")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("latitude", LATITUDE)
                .param("longitude", LONGITUDE)
                .param("criterion", criterion);

        if (fuel != null) {
            request.param("fuel", fuel);
        }

        return mvc.perform(request);
    }

    private String station(String name, String cnpj, double longitude) {
        return stations.register(
                new StationDetailsCommand(
                        name,
                        Cnpj.of(cnpj),
                        null,
                        new StationAddress("Avenida Fixture, 1", "Sao Luis", "MA"),
                        new GeoPoint(-2.5300, longitude),
                        OpeningHours.twentyFourHours()
                ),
                UUID.randomUUID()
        ).value().toString();
    }

    private void price(String station, String fuel, String price, boolean available) {
        jdbc.update(
                """
                INSERT INTO fuel_station_fuels
                    (station_id, fuel, price, price_updated_at, available,
                     unavailable_since, unavailable_reason, version)
                VALUES (?, ?, ?::numeric, ?, ?, ?, ?, 0)
                """,
                UUID.fromString(station),
                fuel,
                price,
                Timestamp.from(Instant.now()),
                available,
                available ? null : Timestamp.from(Instant.now()),
                available ? null : "TEMPORARY_SHORTAGE"
        );
    }

    private String activeUser() {
        String email = "ranking-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(
                new RegisterLocalUserCommand("Maria Silva", Email.of(email), PASSWORD)
        );
        verification.execute(new VerifyEmailCommand(
                preparation.execute(userId).orElseThrow().token()
        ));
        return email;
    }

    private String login(String email) throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(body, "$.accessToken");
    }
}
