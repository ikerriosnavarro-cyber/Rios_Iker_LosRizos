package com.example.rios_iker_losrizos.bbdd;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Descarga los datos de la API (GET /api/sync) y los mete en el SQLite del móvil.
 * <p>Así las pantallas siguen leyendo de SQLite como antes (no he tenido que cambiarlas)
 * y, si se va internet, se sigue viendo la última copia.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public final class Sincronizacion {

    /** Ha ido bien. */
    public static final int OK = 0;
    /** No hay conexión con la API. */
    public static final int SIN_CONEXION = 1;
    /** El token ya no vale (sesión cerrada, cuenta desactivada o datos restablecidos). */
    public static final int SESION_CADUCADA = 2;

    /** Orden para insertar (primero las tablas a las que apuntan las demás). */
    private static final String[] TABLAS = {"usuarios", "user_roles", "clientes", "monitores", "nutricionistas", "actividades",
            "salas", "clases", "reservas", "espera", "notificaciones", "vinculos_nutricion", "dietas", "dieta_comidas",
            "asignaciones_dieta", "diario_comidas", "cumplimiento_dieta", "seguimientos_nutricion", "recompensas", "canjes",
            "movimientos_puntos", "configuracion"};

    private static final ExecutorService HILO = Executors.newSingleThreadExecutor();
    private static long ultima = 0;

    private Sincronizacion() {
    }

    /**
     * Descarga y guarda (espera a que termine).
     * @param c contexto
     * @return OK, SIN_CONEXION o SESION_CADUCADA
     */
    public static synchronized int descargar(Context c) {
        ApiClient.Respuesta r = ApiClient.pedir(c, "GET", "/api/sync", null);
        if (r.codigo == 401 || r.codigo == 403) return SESION_CADUCADA;
        if (!r.ok()) return SIN_CONEXION;
        try {
            guardar(DBHelper.de(c).getWritableDatabase(), r.json.getJSONObject("tablas"));
            ultima = System.currentTimeMillis();
            return OK;
        } catch (Exception e) {
            return SIN_CONEXION;
        }
    }

    /**
     * Descarga en segundo plano (al volver a una pantalla) si hace más de 15 segundos de la última.
     * @param c contexto
     * @param alTerminar se ejecuta en el hilo principal con el resultado (para recargar la pantalla)
     */
    public static void enSegundoPlano(Context c, Resultado alTerminar) {
        if (!ApiClient.enUso(c) || System.currentTimeMillis() - ultima < 15000) return;
        Context app = c.getApplicationContext();
        HILO.execute(() -> {
            int res = descargar(app);
            new Handler(Looper.getMainLooper()).post(() -> alTerminar.hecho(res));
        });
    }

    /** Lo que se hace al acabar la sincronización en segundo plano. */
    public interface Resultado {
        /** @param resultado OK, SIN_CONEXION o SESION_CADUCADA */
        void hecho(int resultado);
    }

    /**
     * Cambia las tablas por las que vienen de la API, todo en una transacción.
     * Se guardan antes la sesión local y las contraseñas cifradas que ya había (la API no las manda),
     * para poder seguir entrando sin internet.
     */
    private static void guardar(SQLiteDatabase db, JSONObject tablas) throws Exception {
        db.beginTransaction();
        try {
            Map<Long, String> claves = new HashMap<>();
            Cursor k = db.rawQuery("SELECT id, password FROM usuarios WHERE password <> ''", null);
            while (k.moveToNext()) claves.put(k.getLong(0), k.getString(1));
            k.close();
            ArrayList<ContentValues> sesiones = new ArrayList<>();
            Cursor s = db.rawQuery("SELECT token, usuario_id, creada_en, caduca_en FROM sesiones", null);
            while (s.moveToNext()) {
                ContentValues v = new ContentValues();
                v.put("token", s.getString(0));
                v.put("usuario_id", s.getLong(1));
                v.put("creada_en", s.getString(2));
                v.put("caduca_en", s.getLong(3));
                sesiones.add(v);
            }
            s.close();

            db.delete("sesiones", null, null);
            db.delete("recuperaciones", null, null);
            for (int i = TABLAS.length - 1; i >= 0; i--) db.delete(TABLAS[i], null, null);

            for (String t : TABLAS) {
                JSONArray filas = tablas.optJSONArray(t);
                if (filas == null) continue;
                for (int i = 0; i < filas.length(); i++) {
                    JSONObject f = filas.getJSONObject(i);
                    ContentValues v = new ContentValues();
                    for (Iterator<String> it = f.keys(); it.hasNext(); ) {
                        String col = it.next();
                        Object val = f.get(col);
                        if (val == JSONObject.NULL) v.putNull(col);
                        else if (val instanceof Integer) v.put(col, (Integer) val);
                        else if (val instanceof Long) v.put(col, (Long) val);
                        else if (val instanceof Number) v.put(col, ((Number) val).longValue());
                        else v.put(col, val.toString());
                    }
                    db.insertOrThrow(t, null, v);
                }
            }
            for (Map.Entry<Long, String> e : claves.entrySet()) {
                db.execSQL("UPDATE usuarios SET password = ? WHERE id = ?", new Object[]{e.getValue(), e.getKey()});
            }
            for (ContentValues v : sesiones) {
                Cursor u = db.rawQuery("SELECT 1 FROM usuarios WHERE id = ?", new String[]{v.getAsString("usuario_id")});
                if (u.moveToFirst()) db.insert("sesiones", null, v);
                u.close();
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
