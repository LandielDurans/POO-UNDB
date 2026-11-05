package br.com.fuelfinder.navigation;

import br.com.fuelfinder.identity.application.port.in.PrepareEmailVerificationUseCase;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserCommand;
import br.com.fuelfinder.identity.application.port.in.RegisterLocalUserUseCase;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailCommand;
import br.com.fuelfinder.identity.application.port.in.VerifyEmailUseCase;
import br.com.fuelfinder.identity.domain.valueobject.Email;
import br.com.fuelfinder.identity.domain.valueobject.UserId;
import br.com.fuelfinder.station.application.port.in.ManageStationsUseCase;
import br.com.fuelfinder.station.application.port.in.StationDetailsCommand;
import br.com.fuelfinder.station.domain.enums.InactivationReason;
import br.com.fuelfinder.station.domain.valueobject.Cnpj;
import br.com.fuelfinder.station.domain.valueobject.GeoPoint;
import br.com.fuelfinder.station.domain.valueobject.OpeningHours;
import br.com.fuelfinder.station.domain.valueobject.StationAddress;
import br.com.fuelfinder.station.domain.valueobject.StationId;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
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
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.lessThan;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Navegacao de ponta a ponta: HTTP, seguranca, modulo de
 * postos e um GraphHopper real (mesma imagem e mesmo
 * config.yml do compose) com um mapa sintetico.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class NavigationApiIntegrationTest {

    static final String GRAPHHOPPER_IMAGE =
            "israelhikingmap/graphhopper@sha256:e5bfc3e2b7f5435ef7963e89a3a47cf8e6cf4b880b0e58514fb3c88572470ab3";

    private static final String PASSWORD = "Senha2026";

    // Coordenadas distintas para procurar nos logs.
    private static final String ORIGIN_LAT = "-2.529877";
    private static final String ORIGIN_LON = "-44.299277";
    private static final String FAR_LAT = "-9.123457";
    private static final String FAR_LON = "-39.123457";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_navigation_test")
                    .withUsername("fuelfinder_test")
                    .withPassword("integration-test-only");

    @Container
    static final GenericContainer<?> graphhopper =
            new GenericContainer<>(DockerImageName.parse(GRAPHHOPPER_IMAGE))
                    .withCopyFileToContainer(
                            MountableFile.forHostPath("infra/graphhopper/config.yml"),
                            "/opt/fuelfinder/config.yml"
                    )
                    .withCopyFileToContainer(
                            MountableFile.forClasspathResource("graphhopper/sao-luis-fixture.osm"),
                            "/opt/fuelfinder/fixture.osm"
                    )
                    .withEnv("JAVA_OPTS", "-Xmx256m -Xms128m")
                    // So flags: o graphhopper.sh da imagem entra em
                    // loop com argumento solto.
                    .withCommand(
                            "-c", "/opt/fuelfinder/config.yml",
                            "-i", "/opt/fuelfinder/fixture.osm",
                            "-o", "/data/fixture-gh",
                            "--host", "0.0.0.0"
                    )
                    .withExposedPorts(8989)
                    .waitingFor(Wait.forHttp("/health")
                            .forPort(8989)
                            .forStatusCode(200)
                            .withStartupTimeout(Duration.ofMinutes(3)));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add(
                "app.navigation.graphhopper.base-url",
                () -> "http://" + graphhopper.getHost() + ":" + graphhopper.getMappedPort(8989)
        );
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

    @Autowired
    private LoggingSystem logging;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM station_audit_events");
        jdbc.update("DELETE FROM station_stations");

        token = login(activeUser());
    }

    @Test
    void shouldRouteToStationWithPortugueseInstructions() throws Exception {
        // No 8 da grade: exige virar a esquerda no no 2.
        StationId station = station("11.222.333/0001-81", -2.5240, -44.2970);

        route(station, ORIGIN_LAT, ORIGIN_LON)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.station.id").value(station.value().toString()))
                .andExpect(jsonPath("$.station.operatingStatus").value("OPEN"))
                .andExpect(jsonPath("$.distanceMeters", allOf(greaterThan(890), lessThan(950))))
                .andExpect(jsonPath("$.durationSeconds", greaterThan(0)))
                .andExpect(jsonPath("$.geometry.type").value("LineString"))
                .andExpect(jsonPath("$.instructions[*].maneuver", contains("CONTINUE", "TURN_LEFT", "ARRIVE")))
                .andExpect(jsonPath("$.instructions[0].streetName").value("Avenida Fixture Sul"))
                .andExpect(jsonPath("$.instructions[1].text").value("Vire à esquerda na Rua Fixture Meio"))
                .andExpect(jsonPath("$.instructions[2].text").value("Destino alcançado!"))
                .andExpect(jsonPath("$.attribution.copyrights", hasItem("OpenStreetMap contributors")))
                .andExpect(jsonPath("$.externalLinks.waze").value(containsString("-2.524000%2C-44.297000")));
    }

    @Test
    void shouldRecalculateFromTheNewPosition() throws Exception {
        StationId station = station("11.222.333/0001-81", -2.5240, -44.2970);

        int first = distance(route(station, ORIGIN_LAT, ORIGIN_LON));

        // O usuario andou: ja esta na Rua Fixture Meio.
        int second = distance(route(station, "-2.526513", "-44.297021"));

        assertTrue(second < first, "recalculo deveria encurtar a rota");
    }

    @Test
    void shouldRouteToTemporarilyClosedStation() throws Exception {
        StationId station = station("11.222.333/0001-81", -2.5240, -44.2970);
        stations.closeTemporarily(station, "Manutencao", UUID.randomUUID());

        route(station, ORIGIN_LAT, ORIGIN_LON)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.station.operatingStatus").value("TEMPORARILY_CLOSED"));
    }

    @Test
    void shouldRequireLogin() throws Exception {
        StationId station = station("11.222.333/0001-81", -2.5240, -44.2970);

        mvc.perform(post("/api/v1/navigation/routes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(station.value(), ORIGIN_LAT, ORIGIN_LON)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void shouldRejectUnknownOrInactiveStation() throws Exception {
        mvc.perform(request(UUID.randomUUID(), ORIGIN_LAT, ORIGIN_LON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));

        StationId station = station("11.222.333/0001-81", -2.5240, -44.2970);
        stations.inactivate(station, InactivationReason.PERMANENTLY_CLOSED, null, UUID.randomUUID());

        route(station, ORIGIN_LAT, ORIGIN_LON)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
    }

    @Test
    void shouldExplainPointsOutsideTheMapWithFallbackLinks() throws Exception {
        StationId inside = station("11.222.333/0001-81", -2.5240, -44.2970);

        route(inside, FAR_LAT, FAR_LON)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ORIGIN_NOT_ROUTABLE"))
                .andExpect(jsonPath("$.externalLinks.googleMaps").value(containsString("-2.524000%2C-44.297000")));

        StationId outside = station("12.ABC.345/01DE-35", -3.987654, -45.987654);

        route(outside, ORIGIN_LAT, ORIGIN_LON)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("DESTINATION_NOT_ROUTABLE"));
    }

    @Test
    void shouldKeepUserPositionOutOfAllLogs(CapturedOutput output) throws Exception {
        StationId station = station("11.222.333/0001-81", -2.5240, -44.2970);

        // Pior caso: Spring Web e o modulo no nivel mais
        // detalhado, como quem depura com debug ou trace.
        List<String> verbose = List.of("org.springframework.web", "br.com.fuelfinder.navigation");
        verbose.forEach(name -> logging.setLogLevel(name, LogLevel.TRACE));

        try {
            route(station, ORIGIN_LAT, ORIGIN_LON).andExpect(status().isOk());
            route(station, FAR_LAT, FAR_LON).andExpect(status().isUnprocessableContent());

            // Formatos errados: a mensagem de erro do JSON traz o
            // valor recebido.
            malformed("""
                    {"stationId": "%s", "origin": "%s,%s"}
                    """.formatted(station.value(), ORIGIN_LAT, ORIGIN_LON));
            malformed("""
                    {"stationId": "%s", "origin": {"latitude": "-2,529877", "longitude": "-44,299277"}}
                    """.formatted(station.value()));
        } finally {
            verbose.forEach(name -> logging.setLogLevel(name, null));
        }

        String graphhopperLogs = graphhopper.getLogs();

        for (String value : List.of("2.529877", "44.299277", "2,529877", "44,299277", "9.123457", "39.123457")) {
            assertFalse(graphhopperLogs.contains(value), "GraphHopper registrou " + value);
            assertFalse(output.getAll().contains(value), "backend registrou " + value);
        }
    }

    private ResultActions route(StationId station, String latitude, String longitude) throws Exception {
        return mvc.perform(request(station.value(), latitude, longitude));
    }

    private void malformed(String body) throws Exception {
        mvc.perform(post("/api/v1/navigation/routes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request(
            UUID stationId, String latitude, String longitude
    ) {
        return post("/api/v1/navigation/routes")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(stationId, latitude, longitude));
    }

    private static String body(UUID stationId, String latitude, String longitude) {
        return """
                {"stationId": "%s", "origin": {"latitude": %s, "longitude": %s}}
                """.formatted(stationId, latitude, longitude);
    }

    private static int distance(ResultActions result) throws Exception {
        String json = result.andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return JsonPath.read(json, "$.distanceMeters");
    }

    private StationId station(String cnpj, double latitude, double longitude) {
        return stations.register(
                new StationDetailsCommand(
                        "Posto Fixture",
                        Cnpj.of(cnpj),
                        null,
                        new StationAddress("Avenida Fixture Leste, 1", "Sao Luis", "MA"),
                        new GeoPoint(latitude, longitude),
                        OpeningHours.twentyFourHours()
                ),
                UUID.randomUUID()
        );
    }

    private String activeUser() {
        String email = "navigation-" + UUID.randomUUID() + "@example.com";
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
