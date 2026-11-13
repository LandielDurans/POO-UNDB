package br.com.fuelfinder.review;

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

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Avaliacoes e favoritos de ponta a ponta (2.34 a 2.40),
 * e a media chegando ao ranking.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ReviewAndFavoriteApiIntegrationTest {

    private static final String ADMIN_EMAIL = "admin@fuelfinder.local";
    private static final String ADMIN_PASSWORD = "AdminSenha2026";
    private static final String PASSWORD = "Senha2026";

    @Container
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer(
                    DockerImageName.parse("postgis/postgis:17-3.5")
                            .asCompatibleSubstituteFor("postgres")
            )
                    .withDatabaseName("fuelfinder_review_test")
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
    private ManageStationsUseCase stations;

    @Autowired
    private RegisterLocalUserUseCase registration;

    @Autowired
    private PrepareEmailVerificationUseCase preparation;

    @Autowired
    private VerifyEmailUseCase verification;

    private String station;
    private String author;
    private String other;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("DELETE FROM review_moderation_events");
        jdbc.update("DELETE FROM review_reviews");
        jdbc.update("DELETE FROM favorite_favorites");
        jdbc.update("DELETE FROM fuel_audit_events");
        jdbc.update("DELETE FROM fuel_price_history");
        jdbc.update("DELETE FROM fuel_station_fuels");
        jdbc.update("DELETE FROM station_managers");
        jdbc.update("DELETE FROM station_audit_events");
        jdbc.update("DELETE FROM station_stations");

        station = station("11.222.333/0001-81");
        author = login(activeUser());
        other = login(activeUser());
    }

    @Test
    void shouldPublishReviewsVisibleToVisitorsWithComputedAverages() throws Exception {
        String reviewId = publish(author, station, review(5, 4, 5, 3, "Atendimento rapido"))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.overall").value(4.25))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.editableUntil").value(notNullValue()))
                .andReturn().getResponse().getContentAsString()
                .transform(body -> JsonPath.read(body, "$.id"));

        publish(other, station, review(3, 2, 3, 4, null)).andExpect(status().isCreated());

        // Visitante le avaliacoes e medias, sem saber quem escreveu.
        mvc.perform(get("/api/v1/stations/" + station + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[1].id").value(reviewId))
                .andExpect(jsonPath("$.items[1].mine").value(false))
                .andExpect(jsonPath("$.items[1].comment").value("Atendimento rapido"));

        mvc.perform(get("/api/v1/stations/" + station + "/reviews/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                // (4,25 + 3,00) / 2.
                .andExpect(jsonPath("$.averageRating").value(3.63))
                .andExpect(jsonPath("$.service").value(4.0))
                .andExpect(jsonPath("$.price").value(3.5));

        // O ranking passa a usar a media.
        mvc.perform(get("/api/v1/rankings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + author)
                        .param("latitude", "-2.5300")
                        .param("longitude", "-44.3000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].averageRating").value(3.63));

        // Mesmo posto antes de 7 dias (2.34).
        publish(author, station, review(4, 4, 4, 4, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_TOO_SOON"))
                .andExpect(jsonPath("$.nextAllowedAt").value(notNullValue()));
    }

    @Test
    void shouldLetOnlyTheAuthorEditForThreeMinutesAndDeleteAnytime() throws Exception {
        String reviewId = id(publish(author, station, review(2, 2, 2, 2, "Fila grande")));

        edit(other, reviewId, review(1, 1, 1, 1, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_OWNED"));

        edit(author, reviewId, review(4, 4, 4, 5, "Melhorou"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overall").value(4.25))
                .andExpect(jsonPath("$.comment").value("Melhorou"));

        // Quatro minutos depois: so excluir.
        jdbc.update(
                "UPDATE review_reviews SET created_at = ?, updated_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofMinutes(4))),
                Timestamp.from(Instant.now().minus(Duration.ofMinutes(4))),
                UUID.fromString(reviewId)
        );

        edit(author, reviewId, review(5, 5, 5, 5, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_EDIT_WINDOW_CLOSED"));

        mvc.perform(delete("/api/v1/reviews/" + reviewId).header(HttpHeaders.AUTHORIZATION, bearer(other)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/v1/reviews/" + reviewId).header(HttpHeaders.AUTHORIZATION, bearer(author)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/reviews/" + reviewId).header(HttpHeaders.AUTHORIZATION, bearer(author)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_REVIEW_STATE"));

        mvc.perform(get("/api/v1/stations/" + station + "/reviews/summary"))
                .andExpect(jsonPath("$.count").value(0))
                .andExpect(jsonPath("$.averageRating").value(nullValue()));

        // Excluir nao reabre o intervalo de 7 dias.
        publish(author, station, review(5, 5, 5, 5, null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_TOO_SOON"));
    }

    @Test
    void shouldLetAdminRemoveReviewsWithAudit() throws Exception {
        String reviewId = id(publish(author, station, review(1, 1, 1, 1, "Conteudo improprio")));
        String admin = login(ADMIN_EMAIL, ADMIN_PASSWORD);

        removal(other, reviewId, "{\"reason\": \"SPAM\"}").andExpect(status().isForbidden());
        removal(admin, reviewId, "{\"reason\": \"OTHER\"}").andExpect(status().isBadRequest());
        removal(admin, reviewId, "{\"reason\": \"OFFENSIVE\"}").andExpect(status().isNoContent());
        removal(admin, reviewId, "{\"reason\": \"OFFENSIVE\"}").andExpect(status().isConflict());

        mvc.perform(get("/api/v1/stations/" + station + "/reviews"))
                .andExpect(jsonPath("$.total").value(0));

        assertEquals("OFFENSIVE", jdbc.queryForObject(
                "SELECT reason FROM review_moderation_events WHERE review_id = ?",
                String.class,
                UUID.fromString(reviewId)
        ));
    }

    @Test
    void shouldValidateReviews() throws Exception {
        mvc.perform(post("/api/v1/stations/" + station + "/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(review(5, 5, 5, 5, null)))
                .andExpect(status().isUnauthorized());

        publish(author, station, review(0, 5, 5, 5, null)).andExpect(status().isBadRequest());
        publish(author, station, review(5, 6, 5, 5, null)).andExpect(status().isBadRequest());
        publish(author, station, "{\"service\": 5, \"cleanliness\": 5, \"fuelQuality\": 5}")
                .andExpect(status().isBadRequest());
        publish(author, station, review(5, 5, 5, 5, "x".repeat(501))).andExpect(status().isBadRequest());
        publish(author, UUID.randomUUID().toString(), review(5, 5, 5, 5, null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));
        edit(author, UUID.randomUUID().toString(), review(5, 5, 5, 5, null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
    }

    @Test
    void shouldManageFavorites() throws Exception {
        String second = station("12.345.678/0001-95");

        favorite(put("/api/v1/me/favorites/" + station), author).andExpect(status().isNoContent());
        favorite(put("/api/v1/me/favorites/" + second), author).andExpect(status().isNoContent());
        // Idempotente.
        favorite(put("/api/v1/me/favorites/" + station), author).andExpect(status().isNoContent());

        favorite(get("/api/v1/me/favorites"), author)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].stationId").value(second))
                .andExpect(jsonPath("$[0].operatingStatus").value("OPEN"));

        // Lista de cada usuario.
        favorite(get("/api/v1/me/favorites"), other).andExpect(jsonPath("$", hasSize(0)));

        favorite(delete("/api/v1/me/favorites/" + second), author).andExpect(status().isNoContent());
        favorite(delete("/api/v1/me/favorites/" + second), author).andExpect(status().isNoContent());

        // Posto inativado sai da lista.
        stations.inactivate(
                StationId.from(UUID.fromString(station)),
                InactivationReason.PERMANENTLY_CLOSED,
                null,
                UUID.randomUUID()
        );
        favorite(get("/api/v1/me/favorites"), author).andExpect(jsonPath("$", hasSize(0)));

        favorite(put("/api/v1/me/favorites/" + station), author)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STATION_NOT_FOUND"));

        mvc.perform(get("/api/v1/me/favorites")).andExpect(status().isUnauthorized());
    }

    private ResultActions publish(String token, String stationId, String body) throws Exception {
        return mvc.perform(post("/api/v1/stations/" + stationId + "/reviews")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions edit(String token, String reviewId, String body) throws Exception {
        return mvc.perform(put("/api/v1/reviews/" + reviewId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions removal(String token, String reviewId, String body) throws Exception {
        return mvc.perform(post("/api/v1/admin/reviews/" + reviewId + "/removal")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions favorite(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String token
    ) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    private static String id(ResultActions result) throws Exception {
        return JsonPath.read(
                result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.id"
        );
    }

    private static String review(int service, int cleanliness, int fuelQuality, int price, String comment) {
        return """
                {"service": %d, "cleanliness": %d, "fuelQuality": %d, "price": %d, "comment": %s}
                """.formatted(
                service, cleanliness, fuelQuality, price,
                comment == null ? "null" : "\"" + comment + "\""
        );
    }

    private String station(String cnpj) {
        return stations.register(
                new StationDetailsCommand(
                        "Posto Fixture",
                        Cnpj.of(cnpj),
                        null,
                        new StationAddress("Avenida Fixture, 1", "Sao Luis", "MA"),
                        new GeoPoint(-2.5300, -44.2950),
                        OpeningHours.twentyFourHours()
                ),
                UUID.randomUUID()
        ).value().toString();
    }

    private String activeUser() {
        String email = "review-" + UUID.randomUUID() + "@example.com";
        UserId userId = registration.execute(
                new RegisterLocalUserCommand("Maria Silva", Email.of(email), PASSWORD)
        );
        verification.execute(new VerifyEmailCommand(
                preparation.execute(userId).orElseThrow().token()
        ));
        return email;
    }

    private String login(String email) throws Exception {
        return login(email, PASSWORD);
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
