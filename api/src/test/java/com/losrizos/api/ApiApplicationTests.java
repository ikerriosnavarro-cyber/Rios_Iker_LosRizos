package com.losrizos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Pruebas de la API contra un PostgreSQL de verdad que Testcontainers levanta en Docker
 * solo para los tests (y luego lo borra). Se arranca la API entera y se le hacen peticiones HTTP
 * como haría el móvil. Hace falta tener Docker abierto.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"losrizos.correo-simulado=true", "losrizos.datos-ejemplo=true"})
class ApiApplicationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Value("${local.server.port}")
    int puerto;

    private final HttpClient http = HttpClient.newHttpClient();

    private String base;

    @BeforeEach
    void preparar() {
        base = "http://localhost:" + puerto;
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String json, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + ruta)).header("Content-Type", "application/json")
                .method(metodo, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String login(String email, String password) throws Exception {
        HttpResponse<String> r = pedir("POST", "/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}", null);
        assertEquals(200, r.statusCode(), r.body());
        Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(r.body());
        assertTrue(m.find());
        return m.group(1);
    }

    @Test
    void sinTokenDa401() throws Exception {
        assertEquals(401, pedir("GET", "/api/clases", null, null).statusCode());
    }

    @Test
    void contraseniaMalaDa401() throws Exception {
        assertEquals(401, pedir("POST", "/api/auth/login", "{\"email\":\"admin@losrizos.com\",\"password\":\"mal\"}", null).statusCode());
    }

    @Test
    void clienteVeElHorarioPeroNoLosClientes() throws Exception {
        String token = login("cliente@losrizos.com", "cliente123");
        HttpResponse<String> clases = pedir("GET", "/api/clases", null, token);
        assertEquals(200, clases.statusCode());
        assertTrue(clases.body().contains("\"actividad\":\"Spinning\""));
        assertEquals(403, pedir("GET", "/api/clientes", null, token).statusCode());
    }

    @Test
    void noSePuedeReservarDosVeces() throws Exception {
        String token = login("cliente@losrizos.com", "cliente123");
        // La clase 1 ya la tiene reservada en los datos de ejemplo
        assertEquals(409, pedir("POST", "/api/reservas", "{\"claseId\":1}", token).statusCode());
    }

    @Test
    void validacionDevuelveLosCampos() throws Exception {
        String token = login("admin@losrizos.com", "admin123");
        HttpResponse<String> r = pedir("POST", "/api/clientes", "{\"nombre\":\"A\",\"apellidos\":\"Pérez\",\"email\":\"malo\"}", token);
        assertEquals(400, r.statusCode());
        assertTrue(r.body().contains("\"email\""));
    }

    @Test
    void elMonitorNoPuedeTenerDosClasesALaVez() throws Exception {
        String token = login("admin@losrizos.com", "admin123");
        // El monitor 1 da Spinning el lunes de 09:00 a 09:50
        HttpResponse<String> r = pedir("POST", "/api/clases",
                "{\"actividadId\":2,\"monitorId\":1,\"salaId\":2,\"diaSemana\":1,\"horaInicio\":\"09:30\",\"capacidad\":10}", token);
        assertEquals(409, r.statusCode());
    }

    @Test
    void despuesDelLogoutElTokenNoVale() throws Exception {
        String token = login("monitor@losrizos.com", "monitor123");
        assertEquals(200, pedir("GET", "/api/auth/yo", null, token).statusCode());
        assertEquals(204, pedir("POST", "/api/auth/logout", null, token).statusCode());
        assertEquals(401, pedir("GET", "/api/auth/yo", null, token).statusCode());
    }
}
