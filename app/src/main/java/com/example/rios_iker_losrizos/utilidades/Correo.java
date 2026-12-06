package com.example.rios_iker_losrizos.utilidades;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.rios_iker_losrizos.BuildConfig;
import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Clase;

import java.io.ByteArrayOutputStream;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.activation.DataHandler;
import javax.mail.AuthenticationFailedException;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;
import javax.mail.util.ByteArrayDataSource;

/**
 * Envía correos de verdad por SMTP con una cuenta de Gmail (JavaMail para Android).
 * - El usuario y la contraseña de aplicación salen de local.properties a través de BuildConfig:
 * nunca están escritos en el código ni se suben a GitHub.
 * - Conectarse a internet no se puede hacer en el hilo principal (la app se congelaría y
 * Android lanzaría NetworkOnMainThreadException), así que se envía en un hilo aparte y
 * el resultado se avisa otra vez en el hilo principal.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Correo {

    /**
     * Resultado del envío
     */
    public static final int ENVIADO = 0;
    /** faltan MAIL_USER o MAIL_APP_PASSWORD */
    public static final int SIN_CONFIGURAR = 1;
    public static final int SIN_INTERNET = 2;
    /** Gmail no acepta el usuario o la contraseña */
    public static final int CREDENCIALES_MAL = 3;
    /** otro fallo (servidor, tiempo de espera…) */
    public static final int ERROR = 4;

    public interface AlTerminar {
        void resultado(int codigo);
    }

    private static final String SERVIDOR = "smtp.gmail.com";
    private static final String PUERTO = "587"; // SMTP con STARTTLS (la conexión se cifra)
    private static final String ESPERA_MS = "15000";
    private static final String REMITENTE = "Los Rizos Fit Hub"; // nombre que se ve en el buzón

    private static final ExecutorService HILO = Executors.newSingleThreadExecutor();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());

    /**
     * Comprueba si local.properties tenía el usuario y la contraseña de aplicación de Gmail.
     * @return true si se puede intentar enviar
     */
    public static boolean configurado() {
        return !BuildConfig.MAIL_USER.isEmpty() && !BuildConfig.MAIL_APP_PASSWORD.isEmpty();
    }

    /**
     * Comprueba si el móvil tiene conexión antes de enviar.
     * @param c contexto
     * @return true si hay red
     */
    public static boolean hayInternet(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        if (cm == null) return false;
        Network red = cm.getActiveNetwork();
        NetworkCapabilities cap = red == null ? null : cm.getNetworkCapabilities(red);
        return cap != null && cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /**
     * Correo con el código para cambiar la contraseña, en el idioma que tenga la app
     */
    public static void enviarRecuperacion(Context c, String para, String nombre, String codigo, AlTerminar alTerminar) {
        if (!configurado()) {
            alTerminar.resultado(SIN_CONFIGURAR);
            return;
        }
        if (!hayInternet(c)) {
            alTerminar.resultado(SIN_INTERNET);
            return;
        }
        // Los textos y el logo se preparan aquí (hilo principal); en el otro hilo solo se envía
        String asunto = c.getString(R.string.correo_asunto);
        String html = htmlRecuperacion(c, nombre, codigo);
        String texto = c.getString(R.string.correo_hola, nombre) + "\n\n" + c.getString(R.string.correo_linea1) + "\n"
                + c.getString(R.string.correo_linea2) + "\n\n" + c.getString(R.string.correo_tu_codigo) + ": " + codigo
                + "\n\n" + c.getString(R.string.correo_ignorar) + "\n\nLos Rizos";
        byte[] logo = leerLogo(c);

        HILO.execute(() -> {
            int r;
            try {
                enviar(para, asunto, texto, html, logo);
                r = ENVIADO;
            } catch (AuthenticationFailedException e) {
                r = CREDENCIALES_MAL;
            } catch (MessagingException e) {
                r = ERROR;
            }
            final int resultado = r;
            PRINCIPAL.post(() -> alTerminar.resultado(resultado));
        });
    }

    /** Tipos de correo de reservas */
    public static final int RESERVA_CONFIRMADA = 0;
    /** estaba en la lista de espera y alguien ha cancelado: ahora tiene plaza */
    public static final int RESERVA_PLAZA_LIBERADA = 1;
    /** la clase estaba llena y se ha apuntado a la lista de espera */
    public static final int RESERVA_LISTA_ESPERA = 2;
    /** el propio cliente ha cancelado la reserva */
    public static final int RESERVA_CANCELADA = 3;
    /** la ha cancelado el centro (el administrador) */
    public static final int RESERVA_CANCELADA_CENTRO = 4;
    /** el centro ha borrado la clase */
    public static final int CLASE_CANCELADA = 5;
    /** ha salido de la lista de espera */
    public static final int SALIDA_LISTA_ESPERA = 6;

    /**
     * Correo al cliente cuando consigue plaza en una clase (o se queda en la lista de espera).
     * Solo se usa cuando la app funciona sin la API (si hay API, el correo lo manda la API).
     * Si no hay correo configurado, el cliente no tiene email o no hay internet, no se manda nada.
     * @param c contexto
     * @param para correo del cliente
     * @param nombre nombre del cliente
     * @param k la clase
     * @param tipo RESERVA_CONFIRMADA, RESERVA_PLAZA_LIBERADA, RESERVA_LISTA_ESPERA, RESERVA_CANCELADA,
     *             RESERVA_CANCELADA_CENTRO, CLASE_CANCELADA o SALIDA_LISTA_ESPERA
     * @param posicion posición en la lista de espera (solo para RESERVA_LISTA_ESPERA)
     */
    public static void enviarReserva(Context c, String para, String nombre, Clase k, int tipo, int posicion) {
        if (!configurado() || para == null || para.trim().isEmpty() || k == null || !hayInternet(c)) return;
        String titulo, linea, nota;
        String color = "#22974F"; // verde si tiene plaza
        if (tipo == RESERVA_CANCELADA || tipo == RESERVA_CANCELADA_CENTRO || tipo == CLASE_CANCELADA) {
            titulo = c.getString(tipo == CLASE_CANCELADA ? R.string.correo_clase_cancelada_asunto : R.string.correo_cancelada_asunto);
            linea = c.getString(tipo == RESERVA_CANCELADA ? R.string.correo_cancelada_linea
                    : tipo == RESERVA_CANCELADA_CENTRO ? R.string.correo_cancelada_centro_linea : R.string.correo_clase_cancelada_linea);
            nota = c.getString(R.string.correo_nota_volver);
            color = "#E7000B"; // rojo
        } else if (tipo == SALIDA_LISTA_ESPERA) {
            titulo = c.getString(R.string.correo_salida_asunto);
            linea = c.getString(R.string.correo_salida_linea);
            nota = c.getString(R.string.correo_nota_volver);
            color = "#5E6878"; // gris
        } else if (tipo == RESERVA_PLAZA_LIBERADA) {
            titulo = c.getString(R.string.correo_plaza_asunto);
            linea = c.getString(R.string.correo_plaza_linea);
            nota = c.getString(R.string.correo_nota_cancelar);
        } else if (tipo == RESERVA_LISTA_ESPERA) {
            titulo = c.getString(R.string.correo_espera_asunto);
            linea = c.getString(R.string.correo_espera_linea, posicion);
            nota = c.getString(R.string.correo_nota_espera);
            color = "#C27A0E"; // ámbar
        } else {
            titulo = c.getString(R.string.correo_reserva_asunto);
            linea = c.getString(R.string.correo_reserva_linea);
            nota = c.getString(R.string.correo_nota_cancelar);
        }
        String cuando = Utilidades.fechaLarga(c, k.fecha);
        String hora = k.horaInicio + " - " + k.horaFin;
        String[][] datos = {
                {c.getString(R.string.actividad), k.actividad},
                {c.getString(R.string.dia), cuando},
                {c.getString(R.string.correo_hora), hora},
                {c.getString(R.string.sala), k.sala},
                {c.getString(R.string.monitor), k.monitor}};
        String asunto = titulo + ": " + k.actividad;
        StringBuilder texto = new StringBuilder(c.getString(R.string.correo_hola, nombre)).append("\n\n").append(linea).append("\n\n");
        for (String[] d : datos) texto.append(d[0]).append(": ").append(d[1]).append("\n");
        texto.append("\n").append(nota).append("\n\nLos Rizos");
        String html = htmlReserva(c, titulo, nombre, linea, datos, nota, color);
        byte[] logo = leerLogo(c);
        HILO.execute(() -> {
            try {
                enviar(para.trim(), asunto, texto.toString(), html, logo);
            } catch (MessagingException e) {
                // la reserva ya está hecha: si el correo falla solo se apunta en el log
                Log.w("Correo", "No se ha podido mandar el correo de la reserva: " + e.getMessage());
            }
        });
    }

    /**
     * El mensaje lleva dos versiones (texto y HTML, el programa de correo elige) y el logo dentro
     */
    private static void enviar(String para, String asunto, String texto, String html, byte[] logo) throws MessagingException {
        Properties p = new Properties();
        p.put("mail.smtp.host", SERVIDOR);
        p.put("mail.smtp.port", PUERTO);
        p.put("mail.smtp.auth", "true");
        p.put("mail.smtp.starttls.enable", "true");
        p.put("mail.smtp.starttls.required", "true");
        p.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        p.put("mail.smtp.connectiontimeout", ESPERA_MS);
        p.put("mail.smtp.timeout", ESPERA_MS);
        p.put("mail.smtp.writetimeout", ESPERA_MS);

        Session sesion = Session.getInstance(p, new javax.mail.Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(BuildConfig.MAIL_USER, BuildConfig.MAIL_APP_PASSWORD);
            }
        });

        MimeMessage m = new MimeMessage(sesion);
        try {
            m.setFrom(new InternetAddress(BuildConfig.MAIL_USER, REMITENTE, "UTF-8"));
        } catch (java.io.UnsupportedEncodingException e) {
            m.setFrom(new InternetAddress(BuildConfig.MAIL_USER));
        }
        m.setRecipients(Message.RecipientType.TO, InternetAddress.parse(para));
        m.setSubject(asunto, "UTF-8");

        // texto + HTML
        MimeMultipart alternativas = new MimeMultipart("alternative");
        MimeBodyPart parteTexto = new MimeBodyPart();
        parteTexto.setText(texto, "UTF-8");
        MimeBodyPart parteHtml = new MimeBodyPart();
        parteHtml.setContent(html, "text/html; charset=UTF-8");
        alternativas.addBodyPart(parteTexto);
        alternativas.addBodyPart(parteHtml);

        // el logo va "pegado" al HTML con un identificador (cid:logo)
        MimeMultipart relacionado = new MimeMultipart("related");
        MimeBodyPart cuerpo = new MimeBodyPart();
        cuerpo.setContent(alternativas);
        relacionado.addBodyPart(cuerpo);
        if (logo != null) {
            MimeBodyPart imagen = new MimeBodyPart();
            imagen.setDataHandler(new DataHandler(new ByteArrayDataSource(logo, "image/png")));
            imagen.setContentID("<logo>");
            imagen.setDisposition(MimeBodyPart.INLINE);
            imagen.setFileName("logo.png");
            relacionado.addBodyPart(imagen);
        }
        m.setContent(relacionado);
        Transport.send(m);
    }

    /**
     * El logo de la app convertido a PNG para meterlo dentro del correo
     */
    private static byte[] leerLogo(Context c) {
        Bitmap logo = BitmapFactory.decodeResource(c.getResources(), R.drawable.logo);
        if (logo == null) return null; // sin logo el correo se envía igual
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        logo.compress(Bitmap.CompressFormat.PNG, 100, out);
        return out.toByteArray();
    }

    /**
     * Diseño del correo: los colores de la app (naranja #EB5708 y azul marino #151D2D).
     * Se usan tablas y estilos dentro de cada etiqueta porque es lo que entienden todos los programas de correo.
     */
    private static String htmlRecuperacion(Context c, String nombre, String codigo) {
        return "<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#EEF1F5;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#EEF1F5;padding:24px 12px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:520px;background:#FFFFFF;border-radius:14px;overflow:hidden;font-family:Arial,Helvetica,sans-serif;color:#151D2D;\">"
                // cabecera azul marino con el logo
                + "<tr><td style=\"background:#151D2D;padding:20px 24px;\">"
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\"><tr>"
                + "<td style=\"padding-right:12px;\"><img src=\"cid:logo\" width=\"44\" height=\"44\" alt=\"Los Rizos\" style=\"display:block;border:0;background:#FFFFFF;border-radius:10px;\"></td>"
                + "<td><div style=\"font-size:20px;font-weight:bold;color:#FFFFFF;letter-spacing:1px;\">LOS RIZOS</div>"
                + "<div style=\"font-size:11px;color:#B8C0CC;letter-spacing:2px;\">" + esc(c.getString(R.string.correo_marca)) + "</div></td>"
                + "</tr></table></td></tr>"
                // franja naranja
                + "<tr><td style=\"background:#EB5708;height:4px;line-height:4px;font-size:0;\">&nbsp;</td></tr>"
                // texto
                + "<tr><td style=\"padding:28px 24px 8px;\">"
                + "<h1 style=\"margin:0 0 14px;font-size:20px;color:#151D2D;\">" + esc(c.getString(R.string.restablecer_password)) + "</h1>"
                + "<p style=\"margin:0 0 10px;font-size:15px;font-weight:bold;\">" + esc(c.getString(R.string.correo_hola, nombre)) + "</p>"
                + "<p style=\"margin:0 0 10px;font-size:14px;line-height:21px;color:#5E6878;\">" + esc(c.getString(R.string.correo_linea1)) + "</p>"
                + "<p style=\"margin:0 0 18px;font-size:14px;line-height:21px;color:#5E6878;\">" + esc(c.getString(R.string.correo_linea2)) + "</p>"
                + "</td></tr>"
                // código grande
                + "<tr><td align=\"center\" style=\"padding:0 24px;\">"
                + "<div style=\"font-size:11px;color:#5E6878;letter-spacing:2px;text-transform:uppercase;margin-bottom:6px;\">" + esc(c.getString(R.string.correo_tu_codigo)) + "</div>"
                + "<div style=\"display:inline-block;background:#FDE9DD;border:2px solid #EB5708;border-radius:12px;padding:14px 26px;"
                + "font-family:'Courier New',monospace;font-size:34px;font-weight:bold;letter-spacing:8px;color:#C94A06;\">" + esc(codigo) + "</div>"
                + "<div style=\"font-size:12px;color:#5E6878;margin-top:10px;\">" + esc(c.getString(R.string.correo_caduca)) + "</div>"
                + "</td></tr>"
                // aviso y pie
                + "<tr><td style=\"padding:22px 24px 26px;\">"
                + "<p style=\"margin:0;font-size:12px;line-height:18px;color:#5E6878;border-top:1px solid #DFE3EA;padding-top:14px;\">" + esc(c.getString(R.string.correo_ignorar)) + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"background:#F6F7F9;padding:14px 24px;font-size:11px;color:#5E6878;text-align:center;\">" + esc(c.getString(R.string.correo_pie)) + "</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    /**
     * Mismo diseño que el correo de recuperar la contraseña, con una tabla con los datos de la clase.
     */
    private static String htmlReserva(Context c, String titulo, String nombre, String linea, String[][] datos, String nota, String color) {
        StringBuilder filas = new StringBuilder();
        for (int i = 0; i < datos.length; i++) {
            filas.append("<tr><td style=\"padding:8px 14px;font-size:12px;color:#5E6878;width:90px;\">").append(esc(datos[i][0])).append("</td>")
                    .append("<td style=\"padding:8px 14px;font-size:14px;color:#151D2D;").append(i == 0 ? "font-weight:bold;" : "").append("\">")
                    .append(esc(datos[i][1] == null ? "" : datos[i][1])).append("</td></tr>");
        }
        return "<!DOCTYPE html><html><body style=\"margin:0;padding:0;background:#EEF1F5;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#EEF1F5;padding:24px 12px;\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:520px;background:#FFFFFF;border-radius:14px;overflow:hidden;font-family:Arial,Helvetica,sans-serif;color:#151D2D;\">"
                // cabecera azul marino con el logo
                + "<tr><td style=\"background:#151D2D;padding:20px 24px;\">"
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\"><tr>"
                + "<td style=\"padding-right:12px;\"><img src=\"cid:logo\" width=\"44\" height=\"44\" alt=\"Los Rizos\" style=\"display:block;border:0;background:#FFFFFF;border-radius:10px;\"></td>"
                + "<td><div style=\"font-size:20px;font-weight:bold;color:#FFFFFF;letter-spacing:1px;\">LOS RIZOS</div>"
                + "<div style=\"font-size:11px;color:#B8C0CC;letter-spacing:2px;\">" + esc(c.getString(R.string.correo_marca)) + "</div></td>"
                + "</tr></table></td></tr>"
                // franja naranja
                + "<tr><td style=\"background:#EB5708;height:4px;line-height:4px;font-size:0;\">&nbsp;</td></tr>"
                // título en verde (plaza), ámbar (esperando), rojo (cancelada) o gris (sale de la lista)
                + "<tr><td style=\"padding:28px 24px 8px;\">"
                + "<h1 style=\"margin:0 0 14px;font-size:20px;color:" + color + ";\">" + esc(titulo) + "</h1>"
                + "<p style=\"margin:0 0 10px;font-size:15px;font-weight:bold;\">" + esc(c.getString(R.string.correo_hola, nombre)) + "</p>"
                + "<p style=\"margin:0 0 16px;font-size:14px;line-height:21px;color:#5E6878;\">" + esc(linea) + "</p>"
                + "</td></tr>"
                // datos de la clase
                + "<tr><td style=\"padding:0 24px;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#F6F7F9;border-left:4px solid #EB5708;border-radius:8px;\">"
                + filas
                + "</table></td></tr>"
                // nota y pie
                + "<tr><td style=\"padding:20px 24px 26px;\">"
                + "<p style=\"margin:0;font-size:12px;line-height:18px;color:#5E6878;border-top:1px solid #DFE3EA;padding-top:14px;\">" + esc(nota) + "</p>"
                + "</td></tr>"
                + "<tr><td style=\"background:#F6F7F9;padding:14px 24px;font-size:11px;color:#5E6878;text-align:center;\">" + esc(c.getString(R.string.correo_pie)) + "</td></tr>"
                + "</table></td></tr></table></body></html>";
    }

    /**
     * Para que un nombre con &lt; o &amp; no rompa el HTML
     */
    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
