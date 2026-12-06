package com.example.rios_iker_losrizos.bbdd;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Looper;

import com.example.rios_iker_losrizos.BuildConfig;
import com.example.rios_iker_losrizos.R;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Habla con la API REST (Spring Boot en Render) usando HttpURLConnection, que ya viene en Android
 * y no necesita ninguna librería. Manda y recibe JSON.
 * <p>La dirección de la API sale de local.properties (API_URL) a través de BuildConfig.
 * Si está vacía, la app funciona como siempre, solo con SQLite.</p>
 * <p>Android no deja usar internet en el hilo principal (daría NetworkOnMainThreadException),
 * así que la petición se hace en otro hilo y aquí se espera la respuesta.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public final class ApiClient {

    /** Dirección de la API sin la barra final (vacía = sin API). */
    public static final String URL_API = BuildConfig.API_URL.trim().replaceAll("/+$", "");

    private static final String PREFS = "losrizos";
    private static final ExecutorService HILOS = Executors.newCachedThreadPool();

    private ApiClient() {
    }

    /**
     * Resultado de una petición.
     */
    public static class Respuesta {
        /** Código HTTP (200, 404...) o 0 si no se ha podido conectar. */
        public int codigo;
        /** Cuerpo en JSON (puede estar vacío). */
        public JSONObject json = new JSONObject();
        /** Cuerpo tal cual (para las respuestas que son listas). */
        public String texto = "";

        /** @return true si el código es 2xx */
        public boolean ok() {
            return codigo >= 200 && codigo < 300;
        }

        /**
         * Mensaje de error para enseñarlo al usuario: el que manda la API o "sin conexión".
         * @param c contexto (para los textos)
         * @return el mensaje
         */
        public String mensaje(Context c) {
            if (codigo == 0) return c.getString(R.string.err_sin_conexion);
            StringBuilder sb = new StringBuilder(json.optString("mensaje", c.getString(R.string.err_sin_conexion)));
            JSONObject campos = json.optJSONObject("campos");
            if (campos != null) {
                for (Iterator<String> it = campos.keys(); it.hasNext(); ) {
                    String k = it.next();
                    sb.append("\n• ").append(k).append(": ").append(campos.optString(k));
                }
            }
            return sb.toString();
        }
    }

    /** @return true si hay una API configurada en local.properties */
    public static boolean configurada() {
        return !URL_API.isEmpty();
    }

    /**
     * @param c contexto
     * @return true si el móvil tiene internet ahora mismo
     */
    public static boolean hayInternet(Context c) {
        ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkCapabilities n = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    /**
     * @param c contexto
     * @return true si se ha entrado con la API (hay token guardado): los cambios van a la API
     */
    public static boolean enUso(Context c) {
        return configurada() && !token(c).isEmpty();
    }

    /**
     * @param c contexto
     * @return el JWT guardado o ""
     */
    public static String token(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("api_token", "");
    }

    /**
     * @param c contexto
     * @param token JWT que ha dado el login ("" para borrarlo)
     */
    public static void guardarToken(Context c, String token) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("api_token", token).apply();
    }

    /**
     * Render apaga la API gratis si nadie la usa en 15 minutos y tarda casi un minuto en encenderse.
     * Al abrir la app se le hace una petición sin esperar la respuesta, para que vaya despertando.
     */
    public static void despertar() {
        if (configurada()) HILOS.execute(() -> hacer("GET", "/actuator/health", null, ""));
    }

    /**
     * Cierra la sesión en la API sin esperar la respuesta.
     * @param jwt token que deja de valer
     */
    public static void avisarLogout(String jwt) {
        if (configurada() && !jwt.isEmpty()) HILOS.execute(() -> hacer("POST", "/api/auth/logout", null, jwt));
    }

    /**
     * Hace una petición con el token guardado y espera la respuesta (como mucho 20 segundos).
     * @param c contexto
     * @param metodo GET, POST, PUT o DELETE
     * @param ruta por ejemplo /api/reservas
     * @param cuerpo JSON que se manda (o null)
     * @return la respuesta
     */
    public static Respuesta pedir(Context c, String metodo, String ruta, JSONObject cuerpo) {
        return pedir(metodo, ruta, cuerpo, token(c));
    }

    /**
     * Igual pero sin token (login, registro y recuperar contraseña).
     * @param metodo método HTTP
     * @param ruta ruta
     * @param cuerpo JSON o null
     * @return la respuesta
     */
    public static Respuesta pedirSinToken(String metodo, String ruta, JSONObject cuerpo) {
        return pedir(metodo, ruta, cuerpo, "");
    }

    private static Respuesta pedir(String metodo, String ruta, JSONObject cuerpo, String token) {
        if (Looper.myLooper() != Looper.getMainLooper()) return hacer(metodo, ruta, cuerpo, token);
        Future<Respuesta> f = HILOS.submit(() -> hacer(metodo, ruta, cuerpo, token));
        try {
            return f.get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            f.cancel(true);
            return new Respuesta(); // código 0: sin conexión
        }
    }

    /** @return el código del idioma elegido en la app (es, en, fr, ca o eu) */
    private static String idiomaApp() {
        LocaleListCompat l = AppCompatDelegate.getApplicationLocales();
        Locale idioma = l.isEmpty() ? Locale.getDefault() : l.get(0);
        return idioma == null ? "es" : idioma.getLanguage();
    }

    /** La petición de verdad (siempre fuera del hilo principal). */
    private static Respuesta hacer(String metodo, String ruta, JSONObject cuerpo, String token) {
        Respuesta r = new Respuesta();
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(URL_API + ruta).openConnection();
            con.setConnectTimeout(8000);
            con.setReadTimeout(15000);
            con.setRequestMethod(metodo);
            con.setRequestProperty("Accept", "application/json");
            if (!token.isEmpty()) con.setRequestProperty("Authorization", "Bearer " + token);
            // El idioma de la app: la API lo usa para mandar los correos de las reservas en ese idioma
            con.setRequestProperty("Accept-Language", idiomaApp());
            if (cuerpo != null) {
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream os = con.getOutputStream()) {
                    os.write(cuerpo.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            r.codigo = con.getResponseCode();
            InputStream is = r.ok() ? con.getInputStream() : con.getErrorStream();
            r.texto = is == null ? "" : leer(is);
            if (r.texto.trim().startsWith("{")) r.json = new JSONObject(r.texto);
        } catch (Exception e) {
            r.codigo = 0;
        } finally {
            if (con != null) con.disconnect();
        }
        return r;
    }

    private static String leer(InputStream is) throws java.io.IOException {
        try (InputStream in = is) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        }
    }

    /**
     * Monta un JSON a partir de parejas clave, valor. Los textos vacíos de fechas se mandan como null.
     * @param claveValor clave1, valor1, clave2, valor2...
     * @return el objeto JSON
     */
    public static JSONObject json(Object... claveValor) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i + 1 < claveValor.length; i += 2) {
                o.put((String) claveValor[i], claveValor[i + 1] == null ? JSONObject.NULL : claveValor[i + 1]);
            }
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
        return o;
    }
}
