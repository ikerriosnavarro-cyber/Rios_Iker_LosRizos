package com.losrizos.api.servicio;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.losrizos.api.bd.Bd;

import jakarta.annotation.PreDestroy;

/**
 * Correos al cliente cuando consigue plaza en una clase (o se queda en la lista de espera).
 * <p>Render, en el plan gratis, no deja conectarse a Gmail por SMTP (tiene cerrados los puertos 25, 465 y 587).
 * Por eso el correo no se manda directamente: se manda por HTTPS a un "relé", un Google Apps Script
 * publicado con mi cuenta de Gmail (api/apps-script/Codigo.gs), y es él quien envía el correo.
 * La dirección del relé y su clave salen de las variables de entorno MAIL_RELAY_URL y MAIL_RELAY_SECRET.</p>
 * <ul>
 *   <li>Si faltan, no se manda nada: solo se apunta en el log (la reserva se hace igual).</li>
 *   <li>Se manda en un hilo aparte y después de guardar la reserva, para que reservar no tarde
 *   y para no mandar un correo de una reserva que al final no se ha guardado.</li>
 *   <li>El correo va en el idioma que usaba el cliente en la app (es, en, fr, ca o eu).</li>
 * </ul>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class CorreoServicio {

    private static final Logger LOG = LoggerFactory.getLogger(CorreoServicio.class);

    /** Tipos de correo. */
    public enum Tipo {
        /** El cliente ha reservado y tiene plaza. */
        CONFIRMADA,
        /** Estaba en la lista de espera y alguien ha cancelado: ahora tiene plaza. */
        PLAZA_LIBERADA,
        /** La clase estaba llena y se ha apuntado a la lista de espera. */
        LISTA_ESPERA
    }

    /** Logo del centro (el mismo que la app), en el repositorio público de GitHub. */
    static final String LOGO = "https://raw.githubusercontent.com/ikerriosnavarro-cyber/Rios_Iker_LosRizos/main/app/src/main/res/drawable-nodpi/logo.png";

    private static final String SELECT_DATOS = "SELECT u.email, u.nombre, u.idioma, a.nombre AS actividad, s.nombre AS sala, "
            + "um.nombre || ' ' || um.apellidos AS monitor, c.dia_semana, c.fecha, "
            + "to_char(c.hora_inicio, 'HH24:MI') || ' - ' || to_char(c.hora_fin, 'HH24:MI') AS hora "
            + "FROM clientes cl JOIN usuarios u ON u.id = cl.usuario_id, clases c "
            + "JOIN actividades a ON a.id = c.actividad_id JOIN salas s ON s.id = c.sala_id "
            + "JOIN monitores m ON m.id = c.monitor_id JOIN usuarios um ON um.id = m.usuario_id "
            + "WHERE cl.id = ? AND c.id = ?";

    private final Bd bd;
    private final String url;
    private final String secreto;
    private final HttpClient http;
    private final ExecutorService hilo = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "correos");
        t.setDaemon(true);
        return t;
    });

    /**
     * @param bd base de datos
     * @param url dirección del Apps Script (MAIL_RELAY_URL)
     * @param secreto clave compartida con el Apps Script (MAIL_RELAY_SECRET)
     */
    public CorreoServicio(Bd bd, @Value("${losrizos.correo.relay-url:}") String url,
            @Value("${losrizos.correo.relay-secret:}") String secreto) {
        this.bd = bd;
        this.url = url.trim();
        this.secreto = secreto.trim();
        // Google contesta con una redirección (302) a la respuesta del script: hay que seguirla
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        if (!configurado()) LOG.info("Correos de reservas desactivados: faltan MAIL_RELAY_URL o MAIL_RELAY_SECRET");
    }

    /** @return true si hay relé configurado */
    public boolean configurado() {
        return !url.isEmpty() && !secreto.isEmpty();
    }

    /**
     * Guarda el idioma que usa el cliente en la app (lo manda en la cabecera Accept-Language).
     * @param usuarioId usuario
     * @param acceptLanguage cabecera tal cual (puede ser null)
     */
    public void guardarIdioma(long usuarioId, String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) return;
        bd.ejecutar("UPDATE usuarios SET idioma = ? WHERE id = ? AND idioma <> ?", idioma(acceptLanguage), usuarioId, idioma(acceptLanguage));
    }

    /**
     * Prepara el correo para cuando se guarde la reserva (si no hay transacción, se manda ya).
     * @param tipo qué ha pasado
     * @param clienteId cliente
     * @param claseId clase
     * @param posicion posición en la lista de espera (solo para LISTA_ESPERA)
     */
    public void avisar(Tipo tipo, long clienteId, long claseId, long posicion) {
        if (!configurado()) {
            LOG.info("[Correo no enviado, relé sin configurar] {} cliente={} clase={}", tipo, clienteId, claseId);
            return;
        }
        Runnable enviar = () -> hilo.execute(() -> enviar(tipo, clienteId, claseId, posicion));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    enviar.run();
                }
            });
        } else {
            enviar.run();
        }
    }

    /** Lee los datos, monta el correo y lo manda al relé. Nunca lanza excepciones (va en otro hilo). */
    private void enviar(Tipo tipo, long clienteId, long claseId, long posicion) {
        try {
            Map<String, Object> d = bd.una(SELECT_DATOS, clienteId, claseId);
            if (d == null) return;
            String para = texto(d.get("email"));
            if (para.isBlank()) {
                LOG.info("El cliente {} no tiene correo: no se manda nada", clienteId);
                return;
            }
            Textos t = Textos.de(texto(d.get("idioma")));
            String actividad = texto(d.get("actividad"));
            String asunto = switch (tipo) {
                case CONFIRMADA -> t.asuntoConfirmada;
                case PLAZA_LIBERADA -> t.asuntoPlaza;
                case LISTA_ESPERA -> t.asuntoEspera;
            } + ": " + actividad;
            String json = "{\"secret\":" + js(secreto) + ",\"to\":" + js(para) + ",\"subject\":" + js(asunto)
                    + ",\"html\":" + js(html(t, tipo, d, posicion)) + "}";
            HttpRequest peticion = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            HttpResponse<String> r = http.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() == 200 && r.body().contains("\"ok\":true")) {
                LOG.info("Correo de {} enviado al cliente {}", tipo, clienteId);
            } else {
                LOG.warn("El relé de correo no ha enviado el correo ({}): {}", r.statusCode(), recortar(r.body()));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            LOG.warn("No se ha podido mandar el correo de {} al cliente {}: {}", tipo, clienteId, e.toString());
        }
    }

    /** Al apagar la API se esperan unos segundos a que salgan los correos pendientes. */
    @PreDestroy
    void cerrar() throws InterruptedException {
        hilo.shutdown();
        hilo.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS);
    }

    // ---------------------------------------------------------------- diseño del correo

    /**
     * Mismo diseño que el correo de recuperar contraseña de la app: azul marino #151D2D y naranja #EB5708,
     * con tablas y estilos en cada etiqueta porque es lo que entienden todos los programas de correo.
     */
    static String html(Textos t, Tipo tipo, Map<String, Object> d, long posicion) {
        int dia = (int) ReservaServicio.num(d, "diaSemana");
        String cuando = t.dias[Math.max(1, Math.min(7, dia)) - 1];
        String fecha = texto(d.get("fecha"));
        if (!fecha.isEmpty()) cuando += " " + LocalDate.parse(fecha).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String titulo, linea, nota;
        switch (tipo) {
            case PLAZA_LIBERADA -> { titulo = t.asuntoPlaza; linea = t.lineaPlaza; nota = t.notaCancelar; }
            case LISTA_ESPERA -> { titulo = t.asuntoEspera; linea = t.lineaEspera.formatted(posicion); nota = t.notaEspera; }
            default -> { titulo = t.asuntoConfirmada; linea = t.lineaConfirmada; nota = t.notaCancelar; }
        }
        String acento = tipo == Tipo.LISTA_ESPERA ? "#C27A0E" : "#22974F";
        return "<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#EEF1F5;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#EEF1F5;padding:24px 12px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:520px;background:#FFFFFF;border-radius:14px;overflow:hidden;font-family:Arial,Helvetica,sans-serif;color:#151D2D;\">"
                // cabecera azul marino con el logo
                + "<tr><td style=\"background:#151D2D;padding:20px 24px;\">"
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\"><tr>"
                + "<td style=\"padding-right:12px;\"><img src=\"" + LOGO + "\" width=\"44\" height=\"44\" alt=\"Los Rizos\" style=\"display:block;border:0;background:#FFFFFF;border-radius:10px;\"></td>"
                + "<td><div style=\"font-size:20px;font-weight:bold;color:#FFFFFF;letter-spacing:1px;\">LOS RIZOS</div>"
                + "<div style=\"font-size:11px;color:#B8C0CC;letter-spacing:2px;\">" + esc(t.marca) + "</div></td>"
                + "</tr></table></td></tr>"
                // franja naranja
                + "<tr><td style=\"background:#EB5708;height:4px;line-height:4px;font-size:0;\">&nbsp;</td></tr>"
                // saludo
                + "<tr><td style=\"padding:28px 24px 8px;\">"
                + "<h1 style=\"margin:0 0 14px;font-size:20px;color:" + acento + ";\">" + esc(titulo) + "</h1>"
                + "<p style=\"margin:0 0 10px;font-size:15px;font-weight:bold;\">" + esc(t.hola.formatted(texto(d.get("nombre")))) + "</p>"
                + "<p style=\"margin:0 0 16px;font-size:14px;line-height:21px;color:#5E6878;\">" + esc(linea) + "</p>"
                + "</td></tr>"
                // datos de la clase
                + "<tr><td style=\"padding:0 24px;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#F6F7F9;border-left:4px solid #EB5708;border-radius:8px;\">"
                + fila(t.actividad, texto(d.get("actividad")), true)
                + fila(t.dia, cuando, false)
                + fila(t.hora, texto(d.get("hora")), false)
                + fila(t.sala, texto(d.get("sala")), false)
                + fila(t.monitor, texto(d.get("monitor")), false)
                + "</table></td></tr>"
                // nota y pie
                + "<tr><td style=\"padding:20px 24px 26px;\">"
                + "<p style=\"margin:0;font-size:12px;line-height:18px;color:#5E6878;border-top:1px solid #DFE3EA;padding-top:14px;\">" + esc(nota) + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"background:#F6F7F9;padding:14px 24px;font-size:11px;color:#5E6878;text-align:center;\">" + esc(t.pie) + "</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    private static String fila(String etiqueta, String valor, boolean destacado) {
        return "<tr><td style=\"padding:8px 14px;font-size:12px;color:#5E6878;width:90px;\">" + esc(etiqueta) + "</td>"
                + "<td style=\"padding:8px 14px;font-size:14px;color:#151D2D;" + (destacado ? "font-weight:bold;" : "") + "\">" + esc(valor) + "</td></tr>";
    }

    /**
     * Pasa la cabecera Accept-Language a uno de los 5 idiomas de la app.
     * @param acceptLanguage por ejemplo "eu", "en-GB" o "fr-FR,fr;q=0.9"
     * @return es, en, fr, ca o eu (español si no es ninguno de ellos)
     */
    public static String idioma(String acceptLanguage) {
        if (acceptLanguage == null) return "es";
        String c = acceptLanguage.trim().toLowerCase(Locale.ROOT);
        c = c.length() >= 2 ? c.substring(0, 2) : c;
        return switch (c) {
            case "en", "fr", "ca", "eu" -> c;
            default -> "es";
        };
    }

    private static String texto(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String recortar(String s) {
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    /** Para que un nombre con &lt; o &amp; no rompa el HTML. */
    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Texto entre comillas para el JSON que se manda al relé. */
    static String js(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (ch < 0x20) b.append(String.format("\\u%04x", (int) ch));
                    else b.append(ch);
                }
            }
        }
        return b.append('"').toString();
    }

    // ---------------------------------------------------------------- textos en los 5 idiomas

    /** Los textos del correo en un idioma (los mismos 5 que la app). */
    static final class Textos {
        final String marca, pie, hola, actividad, dia, hora, sala, monitor;
        final String asuntoConfirmada, asuntoPlaza, asuntoEspera, lineaConfirmada, lineaPlaza, lineaEspera, notaCancelar, notaEspera;
        final String[] dias;

        private Textos(String[] t, String[] dias) {
            marca = t[0]; pie = t[1]; hola = t[2]; actividad = t[3]; dia = t[4]; hora = t[5]; sala = t[6]; monitor = t[7];
            asuntoConfirmada = t[8]; asuntoPlaza = t[9]; asuntoEspera = t[10];
            lineaConfirmada = t[11]; lineaPlaza = t[12]; lineaEspera = t[13]; notaCancelar = t[14]; notaEspera = t[15];
            this.dias = dias;
        }

        static Textos de(String idioma) {
            return switch (idioma(idioma)) {
                case "en" -> EN;
                case "fr" -> FR;
                case "ca" -> CA;
                case "eu" -> EU;
                default -> ES;
            };
        }

        static final Textos ES = new Textos(new String[]{
            "CENTRO DEPORTIVO", "Centro deportivo Los Rizos · Correo automático, por favor no respondas.", "Hola, %s:",
            "Actividad", "Día", "Hora", "Sala", "Monitor",
            "Reserva confirmada", "¡Tienes plaza!", "Estás en la lista de espera",
            "Tu plaza está reservada. Estos son los datos de la clase:",
            "Se ha liberado una plaza y era para ti: tu reserva ya está confirmada. Estos son los datos de la clase:",
            "La clase está completa, pero te hemos apuntado a la lista de espera. Eres el número %d. Si alguien cancela, la plaza pasa a ser tuya y te llegará otro correo.",
            "Si no puedes venir, cancela la reserva desde la app (Mis reservas) para que otra persona pueda ocupar tu plaza.",
            "Si ya no te interesa, puedes salir de la lista de espera desde la app (Lista de espera)."},
            new String[]{"Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"});

        static final Textos EN = new Textos(new String[]{
            "SPORTS CENTRE", "Los Rizos sports centre · Automatic email, please do not reply.", "Hi %s,",
            "Activity", "Day", "Time", "Room", "Instructor",
            "Booking confirmed", "You've got a place!", "You're on the waiting list",
            "Your place is booked. These are the class details:",
            "A place has become free and it's yours: your booking is now confirmed. These are the class details:",
            "The class is full, but we have added you to the waiting list. You are number %d. If someone cancels, the place will be yours and you will get another email.",
            "If you can't come, cancel the booking in the app (My bookings) so someone else can take your place.",
            "If you are no longer interested, you can leave the waiting list in the app (Waiting list)."},
            new String[]{"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"});

        static final Textos FR = new Textos(new String[]{
            "CENTRE SPORTIF", "Centre sportif Los Rizos · E-mail automatique, merci de ne pas répondre.", "Bonjour %s,",
            "Activité", "Jour", "Heure", "Salle", "Moniteur",
            "Réservation confirmée", "Vous avez une place !", "Vous êtes sur la liste d'attente",
            "Votre place est réservée. Voici les détails du cours :",
            "Une place s'est libérée et elle est pour vous : votre réservation est confirmée. Voici les détails du cours :",
            "Le cours est complet, mais nous vous avons inscrit sur la liste d'attente. Vous êtes le numéro %d. Si quelqu'un annule, la place sera à vous et vous recevrez un autre e-mail.",
            "Si vous ne pouvez pas venir, annulez la réservation dans l'application (Mes réservations) pour laisser votre place à quelqu'un d'autre.",
            "Si cela ne vous intéresse plus, vous pouvez quitter la liste d'attente dans l'application (Liste d'attente)."},
            new String[]{"Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"});

        static final Textos CA = new Textos(new String[]{
            "CENTRE ESPORTIU", "Centre esportiu Los Rizos · Correu automàtic, si us plau no responguis.", "Hola, %s:",
            "Activitat", "Dia", "Hora", "Sala", "Monitor",
            "Reserva confirmada", "Tens plaça!", "Ets a la llista d'espera",
            "La teva plaça està reservada. Aquestes són les dades de la classe:",
            "S'ha alliberat una plaça i era per a tu: la teva reserva ja està confirmada. Aquestes són les dades de la classe:",
            "La classe està completa, però t'hem apuntat a la llista d'espera. Ets el número %d. Si algú cancel·la, la plaça passa a ser teva i t'arribarà un altre correu.",
            "Si no pots venir, cancel·la la reserva des de l'app (Les meves reserves) perquè una altra persona pugui ocupar la teva plaça.",
            "Si ja no t'interessa, pots sortir de la llista d'espera des de l'app (Llista d'espera)."},
            new String[]{"Dilluns", "Dimarts", "Dimecres", "Dijous", "Divendres", "Dissabte", "Diumenge"});

        static final Textos EU = new Textos(new String[]{
            "KIROLDEGIA", "Los Rizos kiroldegia · Mezu automatikoa, mesedez ez erantzun.", "Kaixo, %s:",
            "Jarduera", "Eguna", "Ordua", "Aretoa", "Monitorea",
            "Erreserba baieztatua", "Lekua duzu!", "Itxaron-zerrendan zaude",
            "Zure lekua erreserbatuta dago. Hauek dira klasearen datuak:",
            "Leku bat libre geratu da eta zuretzat zen: zure erreserba baieztatuta dago. Hauek dira klasearen datuak:",
            "Klasea beteta dago, baina itxaron-zerrendan sartu zaitugu. %d. postuan zaude. Norbaitek ezeztatzen badu, lekua zurea izango da eta beste mezu bat jasoko duzu.",
            "Ezin baduzu etorri, ezeztatu erreserba aplikaziotik (Nire erreserbak), beste norbaitek zure lekua har dezan.",
            "Jada interesatzen ez bazaizu, itxaron-zerrendatik irten zaitezke aplikaziotik (Itxaron-zerrenda)."},
            new String[]{"Astelehena", "Asteartea", "Asteazkena", "Osteguna", "Ostirala", "Larunbata", "Igandea"});
    }
}
