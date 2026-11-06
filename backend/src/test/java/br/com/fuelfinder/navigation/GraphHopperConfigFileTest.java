package br.com.fuelfinder.navigation;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Trava as regras de privacidade e de recursos do
 * config.yml do GraphHopper (o mesmo usado no compose e
 * no teste de integracao). Os testes rodam a partir de
 * backend/.
 */
class GraphHopperConfigFileTest {

    private static final Path CONFIG = Path.of("infra/graphhopper/config.yml");
    private static final Path START = Path.of("infra/graphhopper/start.sh");

    @Test
    void shouldRouteOnlyByCarWithoutElevation() throws IOException {
        Map<String, Object> graphhopper = section(load(), "graphhopper");

        List<Map<String, Object>> profiles = list(graphhopper.get("profiles"));
        assertEquals(1, profiles.size());
        assertEquals("car", profiles.getFirst().get("name"));
        assertEquals(List.of("car.json"), profiles.getFirst().get("custom_model_files"));
        assertFalse(profiles.getFirst().containsKey("custom_model"));

        assertFalse(graphhopper.containsKey("graph.elevation.provider"));
        assertEquals(List.of(Map.of("profile", "car")), graphhopper.get("profiles_ch"));
    }

    @Test
    void shouldKeepCoordinatesOutOfLogs() throws IOException {
        Map<String, Object> config = load();
        Map<String, Object> server = section(config, "server");

        assertEquals(List.of(), section(server, "request_log").get("appenders"));

        Map<String, Object> admin = list(server.get("admin_connectors")).getFirst();
        assertEquals("localhost", admin.get("bind_host"));

        Map<String, Object> logging = section(config, "logging");

        for (Map<String, Object> appender : list(logging.get("appenders"))) {
            assertEquals("console", appender.get("type"));
        }

        Map<String, Object> loggers = section(logging, "loggers");

        for (String logger : List.of(
                "com.graphhopper.resources.RouteResource",
                "com.graphhopper.http.MultiExceptionMapper",
                "com.graphhopper.http.IllegalArgumentExceptionMapper"
        )) {
            assertEquals("WARN", section(loggers, logger).get("level"), logger);
        }

        // Nenhum logger com appender proprio em arquivo.
        for (Object logger : loggers.values()) {
            Object appenders = ((Map<?, ?>) logger).get("appenders");

            if (appenders != null) {
                for (Map<String, Object> appender : list(appenders)) {
                    assertNotEquals("file", appender.get("type"));
                }
            }
        }
    }

    @Test
    void shouldKeepStartScriptPortable() throws IOException {
        String script = Files.readString(START);

        assertTrue(script.startsWith("#!/bin/sh"));
        assertFalse(script.contains("\r"), "start.sh precisa de fim de linha LF");
        assertFalse(script.contains("--url"), "--url baixaria o mapa a cada subida");
    }

    private static Map<String, Object> load() throws IOException {
        return new Yaml().load(Files.readString(CONFIG));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> section(Map<String, Object> parent, String key) {
        Object value = parent.get(key);
        assertInstanceOf(Map.class, value, key);
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Object value) {
        assertInstanceOf(List.class, value);
        return (List<Map<String, Object>>) value;
    }
}
