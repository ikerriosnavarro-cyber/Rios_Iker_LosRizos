package com.losrizos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.sun.net.httpserver.HttpServer;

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

    /** Correos que le llegan al relé falso (el JSON que manda la API). */
    static final BlockingQueue<String> CORREOS = new LinkedBlockingQueue<>();

    /**
     * Relé de correo falso, en lugar del Apps Script de Google. Igual que Google, contesta al POST
     * con una redirección 302 y la respuesta está en la otra dirección.
     */
    static final HttpServer RELE = crearRele();

    static HttpServer crearRele() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.createContext("/exec", h -> {
                CORREOS.add(new String(h.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                h.getResponseHeaders().add("Location", "/respuesta");
                h.sendResponseHeaders(302, -1);
                h.close();
            });
            s.createContext("/respuesta", h -> {
                byte[] ok = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
                h.sendResponseHeaders(200, ok.length);
                h.getResponseBody().write(ok);
                h.close();
            });
            s.start();
            return s;
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void rele(DynamicPropertyRegistry r) {
        r.add("losrizos.correo.relay-url", () -> "http://localhost:" + RELE.getAddress().getPort() + "/exec");
        r.add("losrizos.correo.relay-secret", () -> "clave-de-prueba");
    }

    @AfterAll
    static void pararRele() {
        RELE.stop(0);
    }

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

    private HttpResponse<String> pedirEnIdioma(String ruta, String json, String token, String idioma) throws Exception {
        HttpRequest r = HttpRequest.newBuilder(URI.create(base + ruta)).header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token).header("Accept-Language", idioma)
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return http.send(r, HttpResponse.BodyHandlers.ofString());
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

    @Test
    void alReservarLeLlegaUnCorreoEnSuIdioma() throws Exception {
        String token = login("cliente@losrizos.com", "cliente123");
        CORREOS.clear();
        // Busca una clase con plaza que todavía no tenga reservada
        int creada = 0;
        for (int clase = 2; clase <= 60 && creada != 201; clase++) {
            creada = pedirEnIdioma("/api/reservas", "{\"claseId\":" + clase + "}", token, "en").statusCode();
        }
        assertEquals(201, creada);
        String correo = CORREOS.poll(15, TimeUnit.SECONDS);
        assertTrue(correo != null, "No ha llegado ningún correo al relé");
        assertTrue(correo.contains("\"secret\":\"clave-de-prueba\""));
        assertTrue(correo.contains("\"to\":\"cliente@losrizos.com\""));
        assertTrue(correo.contains("Booking confirmed"), correo);
    }

    /** Espera hasta 15 segundos a que llegue al relé un correo que contenga el texto. */
    private String correoCon(String texto) throws Exception {
        long fin = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < fin) {
            String c = CORREOS.poll(1, TimeUnit.SECONDS);
            if (c != null && c.contains(texto)) return c;
        }
        return null;
    }

    @Test
    void alCancelarOBorrarLaClaseLeLlegaOtroCorreo() throws Exception {
        String token = login("cliente@losrizos.com", "cliente123");
        String admin = login("admin@losrizos.com", "admin123");
        CORREOS.clear();
        // Una clase con plaza, empezando por el final para no coincidir con la otra prueba
        int clase = 80;
        HttpResponse<String> r = null;
        for (; clase >= 2; clase--) {
            r = pedirEnIdioma("/api/reservas", "{\"claseId\":" + clase + "}", token, "en");
            if (r.statusCode() == 201) break;
        }
        assertEquals(201, r.statusCode());
        assertTrue(correoCon("Booking confirmed") != null, "No ha llegado el correo de la reserva");
        Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(r.body());
        assertTrue(m.find());

        // 1) El cliente cancela
        assertEquals(200, pedirEnIdioma("/api/reservas/" + m.group(1) + "/cancelar", "", token, "en").statusCode());
        assertTrue(correoCon("Booking cancelled") != null, "No ha llegado el correo de reserva cancelada");

        // 2) Vuelve a reservar y el administrador borra la clase
        assertEquals(201, pedirEnIdioma("/api/reservas", "{\"claseId\":" + clase + "}", token, "en").statusCode());
        assertTrue(correoCon("Booking confirmed") != null);
        assertEquals(204, pedir("DELETE", "/api/clases/" + clase, null, admin).statusCode());
        assertTrue(correoCon("Class cancelled") != null, "No ha llegado el correo de clase cancelada");
    }
}
