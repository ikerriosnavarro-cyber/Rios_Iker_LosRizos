package com.example.rios_iker_losrizos.bbdd;

import java.util.Locale;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.modelo.Comida;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.modelo.Recompensa;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.modelo.Sala;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Cifrado;
import com.example.rios_iker_losrizos.utilidades.Correo;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import static com.example.rios_iker_losrizos.bbdd.ApiClient.json;

import java.util.ArrayList;
import java.util.Random;
import java.util.UUID;

import org.json.JSONObject;

/**
 * Todas las consultas a la base de datos (SELECT, INSERT, UPDATE y DELETE).
 * Es lo que en la web hacía store.tsx contra Supabase.
 * Los métodos que pueden fallar devuelven null si todo va bien o el texto del error.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Consultas {

    private final DBHelper helper;
    private final Context ctx;

    /**
     * Prepara el acceso a la base de datos.
     * @param context contexto de la app (para abrir la base de datos y leer los textos)
     */
    public Consultas(Context context) {
        ctx = context;
        helper = DBHelper.de(context);
    }

    // ==================================================================
    // API (modo compartido)
    // Si se ha entrado con la API, los cambios se mandan a la API y luego se
    // descarga otra vez la copia (Sincronizacion). Las lecturas siguen siendo de SQLite.
    // ==================================================================

    /** Lo que devuelve crearRecuperacion cuando el correo lo manda la API. */
    public static final String CODIGO_POR_API = "API";

    /**
     * @return true si se está usando la API (hay que mandarle los cambios)
     */
    public boolean remoto() {
        return ApiClient.enUso(ctx);
    }

    /** true si hay API configurada e internet (para login, registro y recuperar contraseña). */
    private boolean apiDisponible() {
        return ApiClient.configurada() && ApiClient.hayInternet(ctx);
    }

    /**
     * Manda un cambio a la API y, si va bien, vuelve a descargar los datos.
     * @return null si ha ido bien o el mensaje de error
     */
    private String api(String metodo, String ruta, JSONObject cuerpo) {
        ApiClient.Respuesta r = ApiClient.pedir(ctx, metodo, ruta, cuerpo);
        if (!r.ok()) return r.mensaje(ctx);
        Sincronizacion.descargar(ctx);
        return null;
    }

    /** Igual que api() pero para los métodos que no devuelven nada: el error sale en un Toast. */
    private void apiAviso(String metodo, String ruta, JSONObject cuerpo) {
        String error = api(metodo, ruta, cuerpo);
        if (error != null) Utilidades.toast(ctx, error);
    }

    /** Tabla del perfil de un usuario (para las rutas /api/clientes, /api/monitores...). */
    private String tablaDe(Usuario u) {
        return u.esCliente() ? "clientes" : u.esMonitor() ? "monitores" : "nutricionistas";
    }

    private static Object fechaONull(String f) {
        return f == null || f.isEmpty() ? null : f;
    }

    /** Datos del perfil propio para PUT /api/auth/yo (los que no cambian se cogen de la copia local). */
    private JSONObject perfil(Usuario u) {
        return json("nombre", u.nombre, "apellidos", u.apellidos, "email", u.email, "telefono", u.telefono,
                "fechaNacimiento", fechaONull(u.fechaNacimiento), "especialidad", u.especialidad, "descripcion", u.descripcion,
                "horario", u.horario, "colegiado", u.colegiado, "presentacion", u.presentacion);
    }

    private SQLiteDatabase leer() { return helper.getReadableDatabase(); }
    private SQLiteDatabase escribir() { return helper.getWritableDatabase(); }

    /**
     * Devuelve el primer número de una consulta (para los COUNT y SUM)
     */
    public int numero(String sql, String... args) {
        Cursor c = leer().rawQuery(sql, args);
        int n = 0;
        if (c.moveToFirst() && !c.isNull(0)) n = c.getInt(0);
        c.close();
        return n;
    }

    /**
     * Devuelve el primer texto de una consulta (o "" si no hay)
     */
    public String texto(String sql, String... args) {
        Cursor c = leer().rawQuery(sql, args);
        String t = "";
        if (c.moveToFirst() && !c.isNull(0)) t = c.getString(0);
        c.close();
        return t;
    }

    private String s(int id) { return String.valueOf(id); }

    // ==================================================================
    // USUARIOS, LOGIN Y SESIÓN
    // ==================================================================

    // El rol se lee de user_roles (como la función verificar_login de la web).
    // Solo pueden entrar los usuarios activos.
    private static final String SELECT_USUARIO = "SELECT u.id, u.email, u.password, "
            + "COALESCE((SELECT role FROM user_roles r WHERE r.user_id = u.id ORDER BY r.id DESC LIMIT 1), u.rol), "
            + "u.nombre, u.apellidos, u.telefono, u.estado FROM usuarios u ";

    /**
     * La contraseña guardada está cifrada (ver Cifrado): se busca al usuario por el correo
     * y luego se comprueba si la contraseña escrita coincide
     */
    public Usuario login(String email, String password) {
        if (apiDisponible()) {
            ApiClient.Respuesta r = ApiClient.pedirSinToken("POST", "/api/auth/login", json("email", email.trim(), "password", password));
            if (r.codigo == 401 || r.codigo == 403) return null;
            if (r.ok()) {
                ApiClient.guardarToken(ctx, r.json.optString("token"));
                if (Sincronizacion.descargar(ctx) == Sincronizacion.OK) {
                    // Me guardo su contraseña cifrada para poder entrar sin internet la próxima vez
                    int id = r.json.optJSONObject("usuario").optInt("id");
                    cambiarPasswordLocal(id, password);
                    return buscarUsuario(id);
                }
                ApiClient.guardarToken(ctx, "");
            }
            // Si la API no contesta, se intenta con la copia local
        }
        Usuario u = unUsuario(SELECT_USUARIO + "WHERE lower(u.email) = lower(?) AND u.estado = 'activo'", email.trim());
        if (u == null || !Cifrado.coincide(password, u.password)) return null;
        completarPerfil(u);
        return u;
    }

    /**
     * Busca un usuario por su id.
     * @param id id del usuario
     * @return el usuario o null si no existe
     */
    public Usuario buscarUsuario(int id) {
        Usuario u = unUsuario(SELECT_USUARIO + "WHERE u.id = ?", s(id));
        if (u != null) completarPerfil(u);
        return u;
    }

    private Usuario unUsuario(String sql, String... args) {
        Cursor c = leer().rawQuery(sql, args);
        Usuario u = null;
        if (c.moveToFirst()) u = leerUsuario(c);
        c.close();
        return u;
    }

    private Usuario leerUsuario(Cursor c) {
        Usuario u = new Usuario();
        u.id = c.getInt(0);
        u.email = c.getString(1);
        u.password = c.getString(2);
        u.rol = c.getString(3);
        u.nombre = c.getString(4);
        u.apellidos = c.getString(5);
        u.telefono = c.getString(6);
        u.estado = c.getString(7);
        return u;
    }

    /**
     * Rellena los datos de su tabla de perfil (clientes, monitores o nutricionistas)
     */
    private void completarPerfil(Usuario u) {
        Cursor c;
        if (u.esCliente()) {
            c = leer().rawQuery("SELECT id, fecha_nacimiento, fecha_alta FROM clientes WHERE usuario_id = ?", new String[]{s(u.id)});
            if (c.moveToFirst()) {
                u.idPerfil = c.getInt(0);
                u.fechaNacimiento = c.isNull(1) ? "" : c.getString(1);
                u.fechaAlta = c.getString(2);
            }
        } else if (u.esMonitor()) {
            c = leer().rawQuery("SELECT id, especialidad, descripcion, horario FROM monitores WHERE usuario_id = ?", new String[]{s(u.id)});
            if (c.moveToFirst()) {
                u.idPerfil = c.getInt(0);
                u.especialidad = c.getString(1);
                u.descripcion = c.getString(2);
                u.horario = c.getString(3);
            }
        } else if (u.esNutri()) {
            c = leer().rawQuery("SELECT id, numero_colegiado, especialidad, presentacion FROM nutricionistas WHERE usuario_id = ?", new String[]{s(u.id)});
            if (c.moveToFirst()) {
                u.idPerfil = c.getInt(0);
                u.colegiado = c.getString(1);
                u.especialidad = c.getString(2);
                u.presentacion = c.getString(3);
            }
        } else {
            return;
        }
        c.close();
    }

    /**
     * Comprueba si ya hay otro usuario con ese correo.
     * @param email correo que se quiere guardar
     * @param menosUsuarioId id del usuario que se está editando (0 si es nuevo)
     * @return true si el correo ya lo usa otra persona
     */
    public boolean emailExiste(String email, int menosUsuarioId) {
        return numero("SELECT COUNT(*) FROM usuarios WHERE lower(email) = lower(?) AND id <> ?",
                email.trim(), s(menosUsuarioId)) > 0;
    }

    /**
     * Comprueba la contraseña actual de un usuario (para cambiarla).
     * @param usuarioId id del usuario
     * @param password contraseña escrita
     * @return true si coincide con la guardada
     */
    public boolean passwordCorrecta(int usuarioId, String password) {
        return Cifrado.coincide(password, texto("SELECT password FROM usuarios WHERE id = ?", s(usuarioId)));
    }

    /**
     * Guarda una contraseña nueva cifrada con {@link com.example.rios_iker_losrizos.utilidades.Cifrado}.
     * @param usuarioId id del usuario
     * @param nueva contraseña nueva sin cifrar
     */
    public void cambiarPassword(int usuarioId, String nueva) {
        cambiarPasswordLocal(usuarioId, nueva);
    }

    private void cambiarPasswordLocal(int usuarioId, String nueva) {
        ContentValues v = new ContentValues();
        v.put("password", Cifrado.cifrar(nueva));
        escribir().update("usuarios", v, "id = ?", new String[]{s(usuarioId)});
    }

    /**
     * Cambio de contraseña desde el perfil (con la API se comprueba allí la actual).
     * @param usuarioId usuario
     * @param actual contraseña actual
     * @param nueva contraseña nueva
     * @return null si va bien o el error
     */
    public String cambiarPassword(int usuarioId, String actual, String nueva) {
        if (remoto()) {
            ApiClient.Respuesta r = ApiClient.pedir(ctx, "PUT", "/api/auth/password", json("actual", actual, "nueva", nueva));
            if (!r.ok()) return r.mensaje(ctx);
        }
        cambiarPasswordLocal(usuarioId, nueva);
        return null;
    }

    /**
     * Datos comunes del perfil (nombre, apellidos, correo y teléfono)
     */
    public String actualizarDatosUsuario(Usuario u) {
        if (remoto()) {
            Usuario actual = buscarUsuario(u.id);
            if (actual == null) return ctx.getString(R.string.err_sin_conexion);
            actual.nombre = u.nombre.trim();
            actual.apellidos = u.apellidos.trim();
            actual.email = u.email.trim().toLowerCase(Locale.ROOT);
            actual.telefono = u.telefono.trim();
            return api("PUT", "/api/auth/yo", perfil(actual));
        }
        if (emailExiste(u.email, u.id)) return ctx.getString(R.string.err_email_duplicado);
        ContentValues v = new ContentValues();
        v.put("nombre", u.nombre.trim());
        v.put("apellidos", u.apellidos.trim());
        v.put("email", u.email.trim().toLowerCase(Locale.ROOT));
        v.put("telefono", u.telefono.trim());
        escribir().update("usuarios", v, "id = ?", new String[]{s(u.id)});
        return null;
    }

    /**
     * Pasa un usuario de activo a inactivo o al revés.
     * @param usuarioId id del usuario
     */
    public void alternarEstado(int usuarioId) {
        if (remoto()) {
            Usuario u = buscarUsuario(usuarioId);
            if (u == null || u.esAdmin()) return;
            apiAviso("PUT", "/api/" + tablaDe(u) + "/" + u.idPerfil + "/estado", json("estado", "activo".equals(u.estado) ? "inactivo" : "activo"));
            return;
        }
        escribir().execSQL("UPDATE usuarios SET estado = CASE estado WHEN 'activo' THEN 'inactivo' ELSE 'activo' END WHERE id = ?",
                new Object[]{usuarioId});
    }

    // ---------- Sesión (tabla sesiones, 30 días como la web) ----------
    /**
     * Crea una sesión de 30 días para no tener que volver a entrar.
     * @param usuarioId id del usuario que ha entrado
     * @return el token de la sesión
     */
    public String crearSesion(int usuarioId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        ContentValues v = new ContentValues();
        v.put("token", token);
        v.put("usuario_id", usuarioId);
        v.put("creada_en", Utilidades.ahora());
        v.put("caduca_en", System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000);
        escribir().insert("sesiones", null, v);
        return token;
    }

    /**
     * Devuelve el usuario de la sesión si sigue valiendo (y está activo)
     */
    public Usuario usuarioDeSesion(String token) {
        int id = numero("SELECT s.usuario_id FROM sesiones s JOIN usuarios u ON u.id = s.usuario_id "
                + "WHERE s.token = ? AND s.caduca_en > ? AND u.estado = 'activo'", token, String.valueOf(System.currentTimeMillis()));
        return id == 0 ? null : buscarUsuario(id);
    }

    /**
     * Borra la sesión guardada.
     * @param token token de la sesión
     */
    public void cerrarSesion(String token) {
        if (remoto()) {
            // Se avisa a la API en segundo plano (si no hay internet, el token caduca solo)
            ApiClient.avisarLogout(ApiClient.token(ctx));
            ApiClient.guardarToken(ctx, "");
        }
        escribir().delete("sesiones", "token = ?", new String[]{token});
    }

    // ---------- Recuperar contraseña (tabla recuperaciones) ----------
    /**
     * Devuelve el token (lo que en la web iba en el enlace del correo) o null si el correo no existe
     */
    public String crearRecuperacion(String email) {
        if (apiDisponible()) {
            // El código lo crea y lo manda por correo la API
            ApiClient.Respuesta r = ApiClient.pedirSinToken("POST", "/api/auth/recuperar", json("email", email.trim()));
            if (r.ok()) return CODIGO_POR_API;
        }
        int id = numero("SELECT id FROM usuarios WHERE lower(email) = lower(?) AND estado = 'activo'", email.trim());
        if (id == 0) return null;
        // Código corto de 6 cifras para poder escribirlo a mano. SecureRandom (y no Random) para que
        // no se pueda adivinar, y distinto de los que ya hay (token es UNIQUE)
        java.security.SecureRandom azar = new java.security.SecureRandom();
        String token;
        do {
            token = String.valueOf(100000 + azar.nextInt(900000));
        } while (numero("SELECT COUNT(*) FROM recuperaciones WHERE token = ?", token) > 0);
        ContentValues v = new ContentValues();
        v.put("usuario_id", id);
        v.put("token", token);
        v.put("caduca_en", System.currentTimeMillis() + 30L * 60 * 1000); // 30 minutos
        v.put("usada", 0);
        v.put("creada_en", Utilidades.ahora());
        escribir().insert("recuperaciones", null, v);
        return token;
    }

    /**
     * Nombre del usuario de ese correo (para saludar en el correo de recuperación)
     */
    public String nombrePorEmail(String email) {
        return texto("SELECT nombre FROM usuarios WHERE lower(email) = lower(?)", email.trim());
    }

    /**
     * "ok", "invalido", "usado" o "caducado"
     */
    public String usarRecuperacion(String token, String nueva) {
        if (apiDisponible()) {
            ApiClient.Respuesta r = ApiClient.pedirSinToken("POST", "/api/auth/restablecer", json("codigo", token.trim(), "password", nueva));
            if (r.ok()) return "ok";
            if (r.codigo != 0) {
                String m = r.json.optString("mensaje");
                return m.contains("usado") ? "usado" : m.contains("caducado") ? "caducado" : "invalido";
            }
        }
        Cursor c = leer().rawQuery("SELECT id, usuario_id, usada, caduca_en FROM recuperaciones WHERE token = ?", new String[]{token.trim()});
        if (!c.moveToFirst()) {
            c.close();
            return "invalido";
        }
        int id = c.getInt(0), usuario = c.getInt(1), usada = c.getInt(2);
        long caduca = c.getLong(3);
        c.close();
        if (usada == 1) return "usado";
        if (caduca < System.currentTimeMillis()) return "caducado";
        cambiarPassword(usuario, nueva);
        escribir().execSQL("UPDATE recuperaciones SET usada = 1 WHERE id = ?", new Object[]{id});
        return "ok";
    }

    // ==================================================================
    // CLIENTES (administrador)
    // ==================================================================

    /**
     * estado: "" = todos, "activo" o "inactivo"
     */
    public ArrayList<Usuario> listaClientes(String busqueda, String estado) {
        ArrayList<Usuario> lista = new ArrayList<>();
        String b = "%" + busqueda.trim().toLowerCase(Locale.ROOT) + "%";
        Cursor c = leer().rawQuery(SELECT_USUARIO.replace("FROM usuarios u", ", cl.id, cl.fecha_nacimiento, cl.fecha_alta "
                        + "FROM usuarios u JOIN clientes cl ON cl.usuario_id = u.id")
                        + "WHERE (? = '' OR u.estado = ?) AND lower(u.nombre || ' ' || u.apellidos || ' ' || u.email || ' ' || u.telefono) LIKE ? "
                        + "ORDER BY cl.id",
                new String[]{estado, estado, b});
        while (c.moveToNext()) {
            Usuario u = leerUsuario(c);
            u.idPerfil = c.getInt(8);
            u.fechaNacimiento = c.isNull(9) ? "" : c.getString(9);
            u.fechaAlta = c.getString(10);
            lista.add(u);
        }
        c.close();
        return lista;
    }

    /**
     * Busca un cliente por el id de su ficha.
     * @param clienteId id en la tabla clientes
     * @return el cliente o null
     */
    public Usuario buscarCliente(int clienteId) {
        int usuarioId = numero("SELECT usuario_id FROM clientes WHERE id = ?", s(clienteId));
        return usuarioId == 0 ? null : buscarUsuario(usuarioId);
    }

    /**
     * Crea (si u.id == 0) o modifica un usuario de tipo cliente o monitor.
     * La contraseña solo se cambia si viene escrita.
     */
    public String guardarUsuario(Usuario u) {
        if (remoto()) {
            int perfil = u.idPerfil;
            if (u.id != 0 && perfil == 0) {
                Usuario guardado = buscarUsuario(u.id);
                if (guardado != null) perfil = guardado.idPerfil;
            }
            String tabla = u.esCliente() ? "clientes" : "monitores";
            JSONObject cuerpo = json("nombre", u.nombre.trim(), "apellidos", u.apellidos.trim(), "email", u.email.trim(),
                    "telefono", u.telefono.trim(), "password", u.password, "estado", u.estado,
                    "fechaNacimiento", fechaONull(u.fechaNacimiento), "fechaAlta", fechaONull(u.fechaAlta),
                    "especialidad", u.especialidad, "descripcion", u.descripcion == null ? "" : u.descripcion.trim(), "horario", u.horario);
            return u.id == 0 ? api("POST", "/api/" + tabla, cuerpo) : api("PUT", "/api/" + tabla + "/" + perfil, cuerpo);
        }
        if (emailExiste(u.email, u.id)) return ctx.getString(R.string.err_email_duplicado);
        SQLiteDatabase db = escribir();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("nombre", u.nombre.trim());
            v.put("apellidos", u.apellidos.trim());
            v.put("email", u.email.trim().toLowerCase(Locale.ROOT));
            v.put("telefono", u.telefono.trim());
            v.put("estado", u.estado);
            if (!u.password.isEmpty()) v.put("password", Cifrado.cifrar(u.password));

            ContentValues p = new ContentValues();
            if (u.esCliente()) {
                p.put("fecha_nacimiento", u.fechaNacimiento);
                p.put("fecha_alta", u.fechaAlta);
            } else {
                p.put("especialidad", u.especialidad);
                p.put("descripcion", u.descripcion.trim());
                p.put("horario", u.horario);
            }
            String tabla = u.esCliente() ? "clientes" : "monitores";

            if (u.id == 0) {
                v.put("rol", u.rol);
                long id = db.insertOrThrow("usuarios", null, v);
                db.execSQL("INSERT INTO user_roles (user_id, role) VALUES (?, ?)", new Object[]{id, u.rol});
                p.put("usuario_id", id);
                db.insertOrThrow(tabla, null, p);
            } else {
                db.update("usuarios", v, "id = ?", new String[]{s(u.id)});
                db.update(tabla, p, "usuario_id = ?", new String[]{s(u.id)});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return null;
    }

    /**
     * Al borrar el usuario, las claves foráneas (ON DELETE CASCADE) borran su perfil,
     * reservas, lista de espera, clases (si es monitor), notificaciones...
     */
    public void borrarUsuario(int usuarioId) {
        if (remoto()) {
            Usuario u = buscarUsuario(usuarioId);
            if (u != null && !u.esAdmin()) apiAviso("DELETE", "/api/" + tablaDe(u) + "/" + u.idPerfil, null);
            return;
        }
        escribir().delete("usuarios", "id = ?", new String[]{s(usuarioId)});
    }

    /**
     * Cuenta las reservas confirmadas de un cliente (se avisa antes de borrarlo).
     * @param clienteId id del cliente
     * @return número de reservas activas
     */
    public int reservasActivasCliente(int clienteId) {
        return numero("SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND estado <> 'cancelada'", s(clienteId));
    }

    // ==================================================================
    // MONITORES
    // ==================================================================

    /**
     * Lista de monitores, con búsqueda por nombre o correo.
     * @param busqueda texto a buscar ("" = todos)
     * @return los monitores encontrados
     */
    public ArrayList<Usuario> listaMonitores(String busqueda) {
        ArrayList<Usuario> lista = new ArrayList<>();
        String b = "%" + busqueda.trim().toLowerCase(Locale.ROOT) + "%";
        Cursor c = leer().rawQuery(SELECT_USUARIO.replace("FROM usuarios u", ", m.id, m.especialidad, m.descripcion, m.horario "
                        + "FROM usuarios u JOIN monitores m ON m.usuario_id = u.id")
                        + "WHERE lower(u.nombre || ' ' || u.apellidos || ' ' || u.email || ' ' || m.especialidad) LIKE ? ORDER BY m.id",
                new String[]{b});
        while (c.moveToNext()) {
            Usuario u = leerUsuario(c);
            u.idPerfil = c.getInt(8);
            u.especialidad = c.getString(9);
            u.descripcion = c.getString(10);
            u.horario = c.getString(11);
            lista.add(u);
        }
        c.close();
        return lista;
    }

    /**
     * Guarda los datos propios del monitor.
     * @param monitorId id en la tabla monitores
     * @param especialidad actividad en la que está especializado
     * @param horario tramo de horario
     * @param descripcion presentación del monitor
     */
    public void guardarPerfilMonitor(int monitorId, String especialidad, String horario, String descripcion) {
        if (remoto()) {
            Usuario u = buscarUsuario(Utilidades.usuarioLogado.id);
            if (u == null) return;
            u.especialidad = especialidad;
            u.horario = horario;
            u.descripcion = descripcion.trim();
            apiAviso("PUT", "/api/auth/yo", perfil(u));
            return;
        }
        ContentValues v = new ContentValues();
        v.put("especialidad", especialidad);
        v.put("horario", horario);
        v.put("descripcion", descripcion.trim());
        escribir().update("monitores", v, "id = ?", new String[]{s(monitorId)});
    }

    // ==================================================================
    // NUTRICIONISTAS
    // ==================================================================

    /**
     * Lista de nutricionistas.
     * @param soloActivos true para sacar solo los activos (lo que ve el cliente)
     * @return los nutricionistas
     */
    public ArrayList<Usuario> listaNutricionistas(boolean soloActivos) {
        ArrayList<Usuario> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_USUARIO.replace("FROM usuarios u", ", n.id, n.numero_colegiado, n.especialidad, n.presentacion "
                + "FROM usuarios u JOIN nutricionistas n ON n.usuario_id = u.id")
                + (soloActivos ? "WHERE u.estado = 'activo' " : "") + "ORDER BY n.id", null);
        while (c.moveToNext()) {
            Usuario u = leerUsuario(c);
            u.idPerfil = c.getInt(8);
            u.colegiado = c.getString(9);
            u.especialidad = c.getString(10);
            u.presentacion = c.getString(11);
            lista.add(u);
        }
        c.close();
        return lista;
    }

    /**
     * Busca un nutricionista por el id de su ficha.
     * @param nutriId id en la tabla nutricionistas
     * @return el nutricionista o null
     */
    public Usuario buscarNutricionista(int nutriId) {
        int usuarioId = numero("SELECT usuario_id FROM nutricionistas WHERE id = ?", s(nutriId));
        return usuarioId == 0 ? null : buscarUsuario(usuarioId);
    }

    /**
     * Comprueba si el número de colegiado ya está en uso.
     * @param colegiado número de colegiado
     * @param menosNutriId id del nutricionista que se edita (0 si es nuevo)
     * @return true si ya lo tiene otro
     */
    public boolean colegiadoExiste(String colegiado, int menosNutriId) {
        return numero("SELECT COUNT(*) FROM nutricionistas WHERE lower(numero_colegiado) = lower(?) AND id <> ?",
                colegiado.trim(), s(menosNutriId)) > 0;
    }

    /**
     * Registro público de nutricionistas (función registrar_nutricionista de la web)
     */
    public String registrarNutricionista(Usuario u) {
        if (apiDisponible()) {
            ApiClient.Respuesta r = ApiClient.pedirSinToken("POST", "/api/auth/registro-nutricionista", json("nombre", u.nombre.trim(),
                    "apellidos", u.apellidos.trim(), "email", u.email.trim(), "telefono", u.telefono.trim(), "password", u.password,
                    "colegiado", u.colegiado.trim(), "especialidad", u.especialidad.trim(), "presentacion", u.presentacion.trim()));
            if (r.ok()) return null;
            if (r.codigo != 0) return r.mensaje(ctx);
        }
        if (emailExiste(u.email, 0)) return ctx.getString(R.string.err_email_duplicado);
        if (colegiadoExiste(u.colegiado, 0)) return ctx.getString(R.string.err_colegiado_duplicado);
        SQLiteDatabase db = escribir();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("email", u.email.trim().toLowerCase(Locale.ROOT));
            v.put("password", Cifrado.cifrar(u.password));
            v.put("rol", "nutricionista");
            v.put("nombre", u.nombre.trim());
            v.put("apellidos", u.apellidos.trim());
            v.put("telefono", u.telefono.trim());
            v.put("estado", "activo");
            long id = db.insertOrThrow("usuarios", null, v);
            db.execSQL("INSERT INTO user_roles (user_id, role) VALUES (?, 'nutricionista')", new Object[]{id});
            ContentValues n = new ContentValues();
            n.put("usuario_id", id);
            n.put("numero_colegiado", u.colegiado.trim().toUpperCase(Locale.ROOT));
            n.put("especialidad", u.especialidad.trim());
            n.put("presentacion", u.presentacion.trim());
            n.put("creado_en", Utilidades.ahora());
            db.insertOrThrow("nutricionistas", null, n);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return null;
    }

    /**
     * Guarda los datos propios del nutricionista.
     * @param nutriId id en la tabla nutricionistas
     * @param colegiado número de colegiado
     * @param especialidad especialidad
     * @param presentacion texto de presentación
     * @return null si va bien o el texto del error
     */
    public String guardarPerfilNutri(int nutriId, String colegiado, String especialidad, String presentacion) {
        if (remoto()) {
            Usuario u = buscarUsuario(Utilidades.usuarioLogado.id);
            if (u == null) return ctx.getString(R.string.err_sin_conexion);
            u.colegiado = colegiado.trim();
            u.especialidad = especialidad.trim();
            u.presentacion = presentacion.trim();
            return api("PUT", "/api/auth/yo", perfil(u));
        }
        if (colegiadoExiste(colegiado, nutriId)) return ctx.getString(R.string.err_colegiado_duplicado);
        ContentValues v = new ContentValues();
        v.put("numero_colegiado", colegiado.trim().toUpperCase(Locale.ROOT));
        v.put("especialidad", especialidad.trim());
        v.put("presentacion", presentacion.trim());
        escribir().update("nutricionistas", v, "id = ?", new String[]{s(nutriId)});
        return null;
    }

    /**
     * Cuenta los clientes con vínculo activo de un nutricionista.
     * @param nutriId id del nutricionista
     * @return número de clientes
     */
    public int clientesActivosNutri(int nutriId) {
        return numero("SELECT COUNT(*) FROM vinculos_nutricion WHERE nutricionista_id = ? AND estado = 'activo'", s(nutriId));
    }

    // ==================================================================
    // ACTIVIDADES
    // ==================================================================

    /**
     * Catálogo de actividades.
     * @return todas las actividades
     */
    public ArrayList<Actividad> listaActividades() {
        ArrayList<Actividad> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT * FROM actividades ORDER BY id", null);
        while (c.moveToNext()) lista.add(leerActividad(c));
        c.close();
        return lista;
    }

    /**
     * Busca una actividad.
     * @param id id de la actividad
     * @return la actividad o null
     */
    public Actividad buscarActividad(int id) {
        Cursor c = leer().rawQuery("SELECT * FROM actividades WHERE id = ?", new String[]{s(id)});
        Actividad a = c.moveToFirst() ? leerActividad(c) : null;
        c.close();
        return a;
    }

    private Actividad leerActividad(Cursor c) {
        Actividad a = new Actividad();
        a.id = c.getInt(0);
        a.nombre = c.getString(1);
        a.descripcion = c.getString(2);
        a.duracion = c.getInt(3);
        a.capacidadMaxima = c.getInt(4);
        a.nivel = c.getString(5);
        a.imagen = c.getString(6);
        a.estado = c.getString(7);
        return a;
    }

    /**
     * Crea (si el id es 0) o modifica una actividad.
     * @param a actividad con los datos del formulario
     */
    public void guardarActividad(Actividad a) {
        if (remoto()) {
            JSONObject cuerpo = json("nombre", a.nombre.trim(), "descripcion", a.descripcion.trim(), "duracion", a.duracion,
                    "capacidadMaxima", a.capacidadMaxima, "nivel", a.nivel, "imagen", a.imagen, "estado", a.estado);
            apiAviso(a.id == 0 ? "POST" : "PUT", a.id == 0 ? "/api/actividades" : "/api/actividades/" + a.id, cuerpo);
            return;
        }
        ContentValues v = new ContentValues();
        v.put("nombre", a.nombre.trim());
        v.put("descripcion", a.descripcion.trim());
        v.put("duracion", a.duracion);
        v.put("capacidad_maxima", a.capacidadMaxima);
        v.put("nivel", a.nivel);
        v.put("imagen", a.imagen);
        v.put("estado", a.estado);
        if (a.id == 0) {
            escribir().insert("actividades", null, v);
        } else {
            escribir().update("actividades", v, "id = ?", new String[]{s(a.id)});
            // Si cambia la duración, se recalcula la hora de fin de sus clases
            Cursor c = leer().rawQuery("SELECT id, hora_inicio FROM clases WHERE actividad_id = ?", new String[]{s(a.id)});
            while (c.moveToNext()) {
                escribir().execSQL("UPDATE clases SET hora_fin = ? WHERE id = ?",
                        new Object[]{Utilidades.sumarMinutos(c.getString(1), a.duracion), c.getInt(0)});
            }
            c.close();
        }
    }

    /**
     * Borra también sus clases y reservas (ON DELETE CASCADE)
     */
    public void borrarActividad(int id) {
        if (remoto()) {
            apiAviso("DELETE", "/api/actividades/" + id, null);
            return;
        }
        ArrayList<Object[]> avisos = clasesCanceladas("c.actividad_id = ?", id);
        escribir().delete("actividades", "id = ?", new String[]{s(id)});
        mandarClasesCanceladas(avisos);
    }

    // ==================================================================
    // SALAS
    // ==================================================================

    /**
     * Lista de salas del centro.
     * @return todas las salas
     */
    public ArrayList<Sala> listaSalas() {
        ArrayList<Sala> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT * FROM salas ORDER BY id", null);
        while (c.moveToNext()) lista.add(leerSala(c));
        c.close();
        return lista;
    }

    /**
     * Busca una sala.
     * @param id id de la sala
     * @return la sala o null
     */
    public Sala buscarSala(int id) {
        Cursor c = leer().rawQuery("SELECT * FROM salas WHERE id = ?", new String[]{s(id)});
        Sala sala = c.moveToFirst() ? leerSala(c) : null;
        c.close();
        return sala;
    }

    private Sala leerSala(Cursor c) {
        Sala sala = new Sala();
        sala.id = c.getInt(0);
        sala.nombre = c.getString(1);
        sala.capacidad = c.getInt(2);
        sala.ubicacion = c.getString(3);
        sala.equipamiento = c.getString(4);
        sala.estado = c.getString(5);
        return sala;
    }

    /**
     * Crea (si el id es 0) o modifica una sala.
     * @param sala sala con los datos del formulario
     */
    public void guardarSala(Sala sala) {
        if (remoto()) {
            JSONObject cuerpo = json("nombre", sala.nombre.trim(), "capacidad", sala.capacidad, "ubicacion", sala.ubicacion.trim(),
                    "equipamiento", sala.equipamiento.trim(), "estado", sala.estado);
            apiAviso(sala.id == 0 ? "POST" : "PUT", sala.id == 0 ? "/api/salas" : "/api/salas/" + sala.id, cuerpo);
            return;
        }
        ContentValues v = new ContentValues();
        v.put("nombre", sala.nombre.trim());
        v.put("capacidad", sala.capacidad);
        v.put("ubicacion", sala.ubicacion.trim());
        v.put("equipamiento", sala.equipamiento.trim());
        v.put("estado", sala.estado);
        if (sala.id == 0) escribir().insert("salas", null, v);
        else escribir().update("salas", v, "id = ?", new String[]{s(sala.id)});
    }

    /**
     * Borra una sala; por ON DELETE CASCADE se borran también sus clases.
     * @param id id de la sala
     */
    public void borrarSala(int id) {
        if (remoto()) {
            apiAviso("DELETE", "/api/salas/" + id, null);
            return;
        }
        ArrayList<Object[]> avisos = clasesCanceladas("c.sala_id = ?", id);
        escribir().delete("salas", "id = ?", new String[]{s(id)});
        mandarClasesCanceladas(avisos);
    }

    /**
     * Cuenta las clases que se dan en una sala.
     * @param salaId id de la sala
     * @return número de clases
     */
    public int clasesDeSala(int salaId) {
        return numero("SELECT COUNT(*) FROM clases WHERE sala_id = ?", s(salaId));
    }

    // ==================================================================
    // CLASES (horario semanal)
    // ==================================================================

    private static final String SELECT_CLASE = "SELECT c.id, c.actividad_id, c.monitor_id, c.sala_id, c.dia_semana, "
            + "c.hora_inicio, c.hora_fin, c.fecha, c.capacidad, a.nombre, u.nombre || ' ' || u.apellidos, s.nombre, "
            + "a.imagen, a.nivel, (SELECT COUNT(*) FROM reservas r WHERE r.clase_id = c.id AND r.estado <> 'cancelada'), "
            + "a.descripcion, a.duracion "
            + "FROM clases c JOIN actividades a ON a.id = c.actividad_id "
            + "JOIN monitores m ON m.id = c.monitor_id JOIN usuarios u ON u.id = m.usuario_id "
            + "JOIN salas s ON s.id = c.sala_id ";

    /**
     * dia, actividadId y monitorId a 0 = sin filtro
     */
    public ArrayList<Clase> listaClases(int dia, int actividadId, int monitorId, String busqueda) {
        ArrayList<Clase> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_CLASE
                        + "WHERE (CAST(? AS INTEGER) = 0 OR c.dia_semana = ?) AND (CAST(? AS INTEGER) = 0 OR c.actividad_id = ?) AND (CAST(? AS INTEGER) = 0 OR c.monitor_id = ?) "
                        + "AND lower(a.nombre) LIKE ? ORDER BY c.dia_semana, c.hora_inicio",
                new String[]{s(dia), s(dia), s(actividadId), s(actividadId), s(monitorId), s(monitorId),
                        "%" + busqueda.trim().toLowerCase(Locale.ROOT) + "%"});
        while (c.moveToNext()) lista.add(leerClase(c));
        c.close();
        return lista;
    }

    /**
     * Busca una clase del horario con sus plazas ocupadas.
     * @param id id de la clase
     * @return la clase o null
     */
    public Clase buscarClase(int id) {
        Cursor c = leer().rawQuery(SELECT_CLASE + "WHERE c.id = ?", new String[]{s(id)});
        Clase clase = c.moveToFirst() ? leerClase(c) : null;
        c.close();
        return clase;
    }

    private Clase leerClase(Cursor c) {
        Clase k = new Clase();
        k.id = c.getInt(0);
        k.actividadId = c.getInt(1);
        k.monitorId = c.getInt(2);
        k.salaId = c.getInt(3);
        k.diaSemana = c.getInt(4);
        k.horaInicio = c.getString(5);
        k.horaFin = c.getString(6);
        k.fecha = c.getString(7);
        k.capacidad = c.getInt(8);
        k.actividad = c.getString(9);
        k.monitor = c.getString(10);
        k.sala = c.getString(11);
        k.imagen = c.getString(12);
        k.nivel = c.getString(13);
        k.ocupadas = c.getInt(14);
        k.descripcion = c.getString(15);
        k.duracion = c.getInt(16);
        return k;
    }

    /**
     * Guarda un horario. No deja poner al mismo monitor ni la misma sala en dos clases que se pisen
     * (la web solo miraba la hora de inicio; aquí se mira todo el rato que dura la clase).
     */
    public String guardarClase(Clase k) {
        if (remoto()) {
            JSONObject cuerpo = json("actividadId", k.actividadId, "monitorId", k.monitorId, "salaId", k.salaId,
                    "diaSemana", k.diaSemana, "horaInicio", k.horaInicio, "capacidad", k.capacidad);
            return api(k.id == 0 ? "POST" : "PUT", k.id == 0 ? "/api/clases" : "/api/clases/" + k.id, cuerpo);
        }
        Actividad act = buscarActividad(k.actividadId);
        if (act == null) return ctx.getString(R.string.err_actividad_no_valida);
        String fin = Utilidades.sumarMinutos(k.horaInicio, act.duracion);
        if (fin.compareTo(k.horaInicio) <= 0) return ctx.getString(R.string.err_clase_medianoche);
        // Dos clases se pisan si una empieza antes de que acabe la otra (las horas HH:mm se comparan como texto)
        String pisa = "SELECT COUNT(*) FROM clases WHERE id <> ? AND dia_semana = ? AND hora_inicio < ? AND hora_fin > ? AND ";
        int conflictoMonitor = numero(pisa + "monitor_id = ?", s(k.id), s(k.diaSemana), fin, k.horaInicio, s(k.monitorId));
        if (conflictoMonitor > 0) return ctx.getString(R.string.err_monitor_ocupado);
        int conflictoSala = numero(pisa + "sala_id = ?", s(k.id), s(k.diaSemana), fin, k.horaInicio, s(k.salaId));
        if (conflictoSala > 0) return ctx.getString(R.string.err_sala_ocupada);

        ContentValues v = new ContentValues();
        v.put("actividad_id", k.actividadId);
        v.put("monitor_id", k.monitorId);
        v.put("sala_id", k.salaId);
        v.put("dia_semana", k.diaSemana);
        v.put("hora_inicio", k.horaInicio);
        v.put("hora_fin", fin);
        v.put("fecha", Utilidades.fechaDeDia(k.diaSemana));
        v.put("capacidad", k.capacidad);
        if (k.id == 0) escribir().insert("clases", null, v);
        else escribir().update("clases", v, "id = ?", new String[]{s(k.id)});
        return null;
    }

    /**
     * Borra una clase del horario (y sus reservas por CASCADE).
     * @param id id de la clase
     */
    public void borrarClase(int id) {
        if (remoto()) {
            apiAviso("DELETE", "/api/clases/" + id, null);
            return;
        }
        ArrayList<Object[]> avisos = clasesCanceladas("c.id = ?", id);
        escribir().delete("clases", "id = ?", new String[]{s(id)});
        mandarClasesCanceladas(avisos);
    }

    /**
     * Antes de borrar clases, apunta quién tenía plaza en ellas (después ya no estarán los datos).
     * @param where condición sobre clases (c), por ejemplo "c.id = ?"
     * @param id valor de la condición
     * @return pares {cliente, clase} para mandarles el correo
     */
    private ArrayList<Object[]> clasesCanceladas(String where, int id) {
        ArrayList<Object[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT r.cliente_id, r.clase_id FROM reservas r JOIN clases c ON c.id = r.clase_id "
                + "WHERE r.estado = 'confirmada' AND " + where, new String[]{s(id)});
        while (c.moveToNext()) {
            Usuario u = buscarCliente(c.getInt(0));
            Clase k = buscarClase(c.getInt(1));
            if (u != null && k != null) lista.add(new Object[]{u, k});
        }
        c.close();
        return lista;
    }

    /** Manda el correo de "clase cancelada" a los que tenían plaza (si la app tiene el correo configurado). */
    private void mandarClasesCanceladas(ArrayList<Object[]> avisos) {
        for (Object[] a : avisos) {
            Usuario u = (Usuario) a[0];
            Correo.enviarReserva(ctx, u.email, u.nombre, (Clase) a[1], Correo.CLASE_CANCELADA, 0);
        }
    }

    /**
     * Las fechas de las clases son siempre las de la semana actual (como en la web).
     * Cuando empieza una semana nueva, las reservas de la anterior pasan al historial.
     */
    public void actualizarSemana() {
        if (remoto()) return; // con la API lo hace el servidor
        String lunes = Utilidades.fechaDeDia(1);
        if (lunes.equals(texto("SELECT valor FROM configuracion WHERE clave = 'semana'"))) return;
        otorgarPuntos(); // primero se dan los puntos de la semana que acaba
        SQLiteDatabase db = escribir();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE reservas SET estado = 'asistio' WHERE estado = 'confirmada'");
            db.execSQL("DELETE FROM espera");
            for (int dia = 1; dia <= 7; dia++) {
                db.execSQL("UPDATE clases SET fecha = ? WHERE dia_semana = ?", new Object[]{Utilidades.fechaDeDia(dia), dia});
            }
            db.execSQL("INSERT OR REPLACE INTO configuracion (clave, valor) VALUES ('semana', ?)", new Object[]{lunes});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ==================================================================
    // RESERVAS Y LISTA DE ESPERA
    // ==================================================================

    private static final String SELECT_RESERVA = "SELECT r.id, r.cliente_id, r.clase_id, r.estado, r.creada_en, "
            + "uc.nombre || ' ' || uc.apellidos, a.nombre, um.nombre || ' ' || um.apellidos, s.nombre, c.fecha, "
            + "c.hora_inicio || ' - ' || c.hora_fin, a.imagen, c.dia_semana, c.hora_inicio, c.hora_fin "
            + "FROM reservas r JOIN clientes cl ON cl.id = r.cliente_id JOIN usuarios uc ON uc.id = cl.usuario_id "
            + "JOIN clases c ON c.id = r.clase_id JOIN actividades a ON a.id = c.actividad_id "
            + "JOIN monitores m ON m.id = c.monitor_id JOIN usuarios um ON um.id = m.usuario_id "
            + "JOIN salas s ON s.id = c.sala_id ";

    private Reserva leerReserva(Cursor c) {
        Reserva r = new Reserva();
        r.id = c.getInt(0);
        r.clienteId = c.getInt(1);
        r.claseId = c.getInt(2);
        r.estado = c.getString(3);
        r.creadaEn = c.getString(4);
        r.cliente = c.getString(5);
        r.actividad = c.getString(6);
        r.monitor = c.getString(7);
        r.sala = c.getString(8);
        r.fecha = c.getString(9);
        r.hora = c.getString(10);
        r.imagen = c.getString(11);
        r.diaSemana = c.getInt(12);
        r.horaInicio = c.getString(13);
        r.horaFin = c.getString(14);
        return r;
    }

    /**
     * Reservas de un cliente (próximas e historial).
     * @param clienteId id del cliente
     * @return sus reservas
     */
    public ArrayList<Reserva> reservasDeCliente(int clienteId) {
        ArrayList<Reserva> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_RESERVA + "WHERE r.cliente_id = ? ORDER BY c.dia_semana, c.hora_inicio", new String[]{s(clienteId)});
        while (c.moveToNext()) lista.add(leerReserva(c));
        c.close();
        return lista;
    }

    /**
     * Alumnos apuntados a una clase (para el monitor)
     */
    public ArrayList<Reserva> reservasDeClase(int claseId) {
        ArrayList<Reserva> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_RESERVA + "WHERE r.clase_id = ? AND r.estado <> 'cancelada' ORDER BY uc.nombre", new String[]{s(claseId)});
        while (c.moveToNext()) lista.add(leerReserva(c));
        c.close();
        return lista;
    }

    /**
     * Filtros del administrador (0 o "" = sin filtro)
     */
    public ArrayList<Reserva> listaReservas(String busqueda, int actividadId, int monitorId, String estado, String fecha) {
        ArrayList<Reserva> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_RESERVA
                        + "WHERE lower(uc.nombre || ' ' || uc.apellidos || ' ' || uc.email) LIKE ? AND (CAST(? AS INTEGER) = 0 OR c.actividad_id = ?) "
                        + "AND (CAST(? AS INTEGER) = 0 OR c.monitor_id = ?) AND (? = '' OR r.estado = ?) AND (? = '' OR c.fecha = ?) "
                        + "ORDER BY r.creada_en DESC, r.id DESC",
                new String[]{"%" + busqueda.trim().toLowerCase(Locale.ROOT) + "%", s(actividadId), s(actividadId), s(monitorId), s(monitorId),
                        estado, estado, fecha, fecha});
        while (c.moveToNext()) lista.add(leerReserva(c));
        c.close();
        return lista;
    }

    /**
     * Últimas reservas hechas en el centro (inicio del administrador).
     * @param cuantas número máximo
     * @return las reservas más recientes
     */
    public ArrayList<Reserva> ultimasReservas(int cuantas) {
        ArrayList<Reserva> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_RESERVA + "WHERE r.estado <> 'cancelada' ORDER BY r.id DESC LIMIT " + cuantas, null);
        while (c.moveToNext()) lista.add(leerReserva(c));
        c.close();
        return lista;
    }

    /**
     * Comprueba si el cliente ya tiene reserva confirmada en una clase.
     * @param clienteId id del cliente
     * @param claseId id de la clase
     * @return true si ya la tiene
     */
    public boolean tieneReserva(int clienteId, int claseId) {
        return numero("SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND clase_id = ? AND estado <> 'cancelada'",
                s(clienteId), s(claseId)) > 0;
    }

    /**
     * Comprueba si el cliente está en la lista de espera de una clase.
     * @param clienteId id del cliente
     * @param claseId id de la clase
     * @return true si está en la cola
     */
    public boolean estaEnEspera(int clienteId, int claseId) {
        return numero("SELECT COUNT(*) FROM espera WHERE cliente_id = ? AND clase_id = ?", s(clienteId), s(claseId)) > 0;
    }

    private int usuarioDeCliente(int clienteId) {
        return numero("SELECT usuario_id FROM clientes WHERE id = ?", s(clienteId));
    }

    /**
     * Reservar una plaza. Devuelve null si va bien o el error.
     */
    public String reservar(int clienteId, int claseId) {
        if (remoto()) return api("POST", "/api/reservas", json("claseId", claseId));
        Clase k = buscarClase(claseId);
        if (k == null) return ctx.getString(R.string.err_clase_no_existe);
        if (tieneReserva(clienteId, claseId)) return ctx.getString(R.string.err_ya_reservada);
        if (k.completa()) return ctx.getString(R.string.err_clase_completa);
        ContentValues v = new ContentValues();
        v.put("cliente_id", clienteId);
        v.put("clase_id", claseId);
        v.put("estado", "confirmada");
        v.put("creada_en", Utilidades.ahora());
        escribir().insert("reservas", null, v);
        notificar(usuarioDeCliente(clienteId), "Reserva confirmada",
                "Tu reserva de " + k.actividad + " ha sido confirmada.", "exito");
        // Aviso al monitor, como en los datos de la web
        int usuarioMonitor = numero("SELECT usuario_id FROM monitores WHERE id = ?", s(k.monitorId));
        Usuario cliente = buscarCliente(clienteId);
        if (cliente != null) {
            notificar(usuarioMonitor, "Nuevo alumno inscrito",
                    cliente.nombreCompleto() + " se ha inscrito en tu clase de " + k.actividad + ".", "info");
            // Correo de confirmación al cliente (solo si la app tiene el correo configurado)
            Correo.enviarReserva(ctx, cliente.email, cliente.nombre, k, Correo.RESERVA_CONFIRMADA, 0);
        }
        return null;
    }

    /**
     * Cancela y, si hay alguien en la lista de espera, el primero ocupa la plaza.
     * Devuelve el mensaje que se enseña.
     */
    public String cancelarReserva(int reservaId) {
        return cancelarReserva(reservaId, false);
    }

    /**
     * Cancela una reserva (el cliente o el centro) y avisa por correo.
     * @param reservaId id de la reserva
     * @param porElCentro true si la cancela el administrador (cambia el texto del correo)
     * @return el mensaje que se enseña
     */
    public String cancelarReserva(int reservaId, boolean porElCentro) {
        if (remoto()) {
            ApiClient.Respuesta r = ApiClient.pedir(ctx, "POST", "/api/reservas/" + reservaId + "/cancelar", null);
            if (!r.ok()) return r.mensaje(ctx);
            Sincronizacion.descargar(ctx);
            return ctx.getString(r.json.has("clienteDeEspera") ? R.string.ok_cancelada_espera : R.string.ok_cancelada);
        }
        Cursor c = leer().rawQuery("SELECT cliente_id, clase_id FROM reservas WHERE id = ?", new String[]{s(reservaId)});
        if (!c.moveToFirst()) {
            c.close();
            return ctx.getString(R.string.err_reserva_no_existe);
        }
        int clienteId = c.getInt(0), claseId = c.getInt(1);
        c.close();
        Clase k = buscarClase(claseId);
        // Todo en una transacción: o se cancela y se pasa al siguiente de la cola, o no se hace nada
        SQLiteDatabase db = escribir();
        String mensaje;
        int clienteConPlaza = 0; // el de la lista de espera que se queda con la plaza
        db.beginTransaction();
        try {
            db.execSQL("UPDATE reservas SET estado = 'cancelada' WHERE id = ?", new Object[]{reservaId});
            notificar(usuarioDeCliente(clienteId), "Reserva cancelada",
                    "Tu reserva de " + k.actividad + " ha sido cancelada.", "info");
            mensaje = ctx.getString(R.string.ok_cancelada);

            // El primero de la cola (el que se apuntó antes) pasa a tener plaza
            Cursor e = db.rawQuery("SELECT id, cliente_id FROM espera WHERE clase_id = ? ORDER BY creada_en, id LIMIT 1",
                    new String[]{s(claseId)});
            if (e.moveToFirst()) {
                int esperaId = e.getInt(0), siguiente = e.getInt(1);
                db.delete("espera", "id = ?", new String[]{s(esperaId)});
                ContentValues v = new ContentValues();
                v.put("cliente_id", siguiente);
                v.put("clase_id", claseId);
                v.put("estado", "confirmada");
                v.put("creada_en", Utilidades.ahora());
                db.insertOrThrow("reservas", null, v);
                notificar(usuarioDeCliente(siguiente), "Plaza disponible",
                        "Se ha liberado una plaza de " + k.actividad + " y tu reserva está confirmada.", "exito");
                mensaje = ctx.getString(R.string.ok_cancelada_espera);
                clienteConPlaza = siguiente;
            }
            e.close();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        // Los correos se mandan cuando ya está guardado (fuera de la transacción)
        Usuario quienCancela = buscarCliente(clienteId);
        if (quienCancela != null) {
            Correo.enviarReserva(ctx, quienCancela.email, quienCancela.nombre, k,
                    porElCentro ? Correo.RESERVA_CANCELADA_CENTRO : Correo.RESERVA_CANCELADA, 0);
        }
        if (clienteConPlaza != 0) {
            Usuario u = buscarCliente(clienteConPlaza);
            if (u != null) Correo.enviarReserva(ctx, u.email, u.nombre, buscarClase(claseId), Correo.RESERVA_PLAZA_LIBERADA, 0);
        }
        return mensaje;
    }

    /**
     * Cambia el estado de una reserva (confirmada, asistio, no_asistio).
     * @param reservaId id de la reserva
     * @param estado estado nuevo
     */
    public void cambiarEstadoReserva(int reservaId, String estado) {
        if (remoto()) {
            apiAviso("PUT", "/api/reservas/" + reservaId + "/estado", json("estado", estado));
            return;
        }
        escribir().execSQL("UPDATE reservas SET estado = ? WHERE id = ?", new Object[]{estado, reservaId});
    }

    /**
     * Apunta al cliente en la lista de espera de una clase llena.
     * @param clienteId id del cliente
     * @param claseId id de la clase
     * @return null si va bien o el texto del error
     */
    public String apuntarEspera(int clienteId, int claseId) {
        if (remoto()) return api("POST", "/api/espera", json("claseId", claseId));
        if (estaEnEspera(clienteId, claseId)) return ctx.getString(R.string.err_ya_en_espera);
        if (tieneReserva(clienteId, claseId)) return ctx.getString(R.string.err_ya_reservada);
        ContentValues v = new ContentValues();
        v.put("cliente_id", clienteId);
        v.put("clase_id", claseId);
        v.put("creada_en", Utilidades.ahora());
        escribir().insert("espera", null, v);
        Usuario u = buscarCliente(clienteId);
        if (u != null) {
            Correo.enviarReserva(ctx, u.email, u.nombre, buscarClase(claseId), Correo.RESERVA_LISTA_ESPERA,
                    posicionEspera(clienteId, claseId));
        }
        return null;
    }

    /**
     * Posición del cliente en la cola (1 = el primero).
     * @param clienteId id del cliente
     * @param claseId id de la clase
     * @return su posición
     */
    public int posicionEspera(int clienteId, int claseId) {
        return numero("SELECT COUNT(*) FROM espera WHERE clase_id = ? AND (creada_en < (SELECT creada_en FROM espera WHERE cliente_id = ? AND clase_id = ?) "
                        + "OR (creada_en = (SELECT creada_en FROM espera WHERE cliente_id = ? AND clase_id = ?) "
                        + "AND id <= (SELECT id FROM espera WHERE cliente_id = ? AND clase_id = ?)))",
                s(claseId), s(clienteId), s(claseId), s(clienteId), s(claseId), s(clienteId), s(claseId));
    }

    /**
     * Número de personas en la lista de espera de una clase.
     * @param claseId id de la clase
     * @return tamaño de la cola
     */
    public int totalEspera(int claseId) {
        return numero("SELECT COUNT(*) FROM espera WHERE clase_id = ?", s(claseId));
    }

    /**
     * Clases en las que el cliente está en lista de espera
     */
    public ArrayList<Clase> clasesEnEspera(int clienteId) {
        ArrayList<Clase> lista = new ArrayList<>();
        Cursor c = leer().rawQuery(SELECT_CLASE + "WHERE c.id IN (SELECT clase_id FROM espera WHERE cliente_id = ?) "
                + "ORDER BY c.dia_semana, c.hora_inicio", new String[]{s(clienteId)});
        while (c.moveToNext()) lista.add(leerClase(c));
        c.close();
        return lista;
    }

    /**
     * Saca al cliente de la lista de espera.
     * @param clienteId id del cliente
     * @param claseId id de la clase
     */
    public void salirEspera(int clienteId, int claseId) {
        if (remoto()) {
            apiAviso("DELETE", "/api/espera/" + claseId, null);
            return;
        }
        if (escribir().delete("espera", "cliente_id = ? AND clase_id = ?", new String[]{s(clienteId), s(claseId)}) > 0) {
            Usuario u = buscarCliente(clienteId);
            if (u != null) Correo.enviarReserva(ctx, u.email, u.nombre, buscarClase(claseId), Correo.SALIDA_LISTA_ESPERA, 0);
        }
    }

    // ==================================================================
    // NOTIFICACIONES
    // ==================================================================

    /**
     * Crea una notificación para la campana de un usuario.
     * @param usuarioId id del usuario
     * @param titulo título
     * @param mensaje texto
     * @param tipo exito, info, aviso o error
     */
    public void notificar(int usuarioId, String titulo, String mensaje, String tipo) {
        if (remoto()) return; // con la API las notificaciones las crea el servidor
        if (usuarioId == 0) return;
        ContentValues v = new ContentValues();
        v.put("usuario_id", usuarioId);
        v.put("titulo", titulo);
        v.put("mensaje", mensaje);
        v.put("tipo", tipo);
        v.put("leida", 0);
        v.put("creada_en", Utilidades.ahora());
        escribir().insert("notificaciones", null, v);
    }

    /**
     * Cada elemento: {titulo, mensaje, tipo, leida (0/1), creada_en}
     */
    public ArrayList<String[]> notificaciones(int usuarioId, int limite) {
        ArrayList<String[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT titulo, mensaje, tipo, leida, creada_en FROM notificaciones WHERE usuario_id = ? "
                + "ORDER BY creada_en DESC, id DESC LIMIT " + limite, new String[]{s(usuarioId)});
        while (c.moveToNext()) {
            lista.add(new String[]{c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)});
        }
        c.close();
        return lista;
    }

    /**
     * Cuenta las notificaciones sin leer (número de la campana).
     * @param usuarioId id del usuario
     * @return notificaciones sin leer
     */
    public int noLeidas(int usuarioId) {
        return numero("SELECT COUNT(*) FROM notificaciones WHERE usuario_id = ? AND leida = 0", s(usuarioId));
    }

    /**
     * Marca todas las notificaciones del usuario como leídas.
     * @param usuarioId id del usuario
     */
    public void marcarLeidas(int usuarioId) {
        if (remoto()) {
            apiAviso("POST", "/api/notificaciones/leidas", null);
            return;
        }
        escribir().execSQL("UPDATE notificaciones SET leida = 1 WHERE usuario_id = ?", new Object[]{usuarioId});
    }

    // ==================================================================
    // PUNTOS Y PREMIOS
    // ==================================================================

    /**
     * 100 puntos por cada hora de clase reservada y ya terminada (función otorgar_puntos de la web).
     * Como reserva_id es UNIQUE en movimientos_puntos, una reserva nunca da puntos dos veces.
     */
    public void otorgarPuntos() {
        if (remoto()) return; // con la API los da el servidor
        String ahora = Utilidades.hoy() + " " + Utilidades.horaActual();
        Cursor c = leer().rawQuery("SELECT r.id, r.cliente_id, a.duracion, a.nombre, c.fecha FROM reservas r "
                + "JOIN clases c ON c.id = r.clase_id JOIN actividades a ON a.id = c.actividad_id "
                + "WHERE r.estado IN ('confirmada','asistio') AND (c.fecha || ' ' || c.hora_fin) < ? "
                + "AND NOT EXISTS (SELECT 1 FROM movimientos_puntos m WHERE m.reserva_id = r.id)", new String[]{ahora});
        while (c.moveToNext()) {
            ContentValues v = new ContentValues();
            v.put("cliente_id", c.getInt(1));
            v.put("reserva_id", c.getInt(0));
            v.put("puntos", Math.max(1, Math.round(c.getInt(2) * 100f / 60)));
            v.put("motivo", c.getString(3));
            v.put("fecha", c.getString(4));
            escribir().insertWithOnConflict("movimientos_puntos", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        }
        c.close();
    }

    /**
     * Saldo de puntos del cliente (suma de sus movimientos).
     * @param clienteId id del cliente
     * @return puntos disponibles
     */
    public int saldo(int clienteId) {
        return numero("SELECT COALESCE(SUM(puntos), 0) FROM movimientos_puntos WHERE cliente_id = ?", s(clienteId));
    }

    /**
     * Cada elemento: {motivo, fecha, puntos, es canje (1/0)}
     */
    public ArrayList<String[]> movimientos(int clienteId) {
        ArrayList<String[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT motivo, fecha, puntos, canje_id IS NOT NULL FROM movimientos_puntos "
                + "WHERE cliente_id = ? ORDER BY fecha DESC, id DESC", new String[]{s(clienteId)});
        while (c.moveToNext()) lista.add(new String[]{c.getString(0), c.getString(1), c.getString(2), c.getString(3)});
        c.close();
        return lista;
    }

    /**
     * Catálogo de premios.
     * @param soloActivas true para sacar solo los que se pueden canjear
     * @return los premios ordenados por puntos
     */
    public ArrayList<Recompensa> listaRecompensas(boolean soloActivas) {
        ArrayList<Recompensa> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT id, nombre, descripcion, puntos, activa FROM recompensas "
                + (soloActivas ? "WHERE activa = 1 " : "") + "ORDER BY puntos", null);
        while (c.moveToNext()) {
            Recompensa r = new Recompensa();
            r.id = c.getInt(0);
            r.nombre = c.getString(1);
            r.descripcion = c.getString(2);
            r.puntos = c.getInt(3);
            r.activa = c.getInt(4) == 1;
            lista.add(r);
        }
        c.close();
        return lista;
    }

    /**
     * Crea (si el id es 0) o modifica un premio.
     * @param r premio con los datos del formulario
     */
    public void guardarRecompensa(Recompensa r) {
        if (remoto()) {
            JSONObject cuerpo = json("nombre", r.nombre.trim(), "descripcion", r.descripcion.trim(), "puntos", r.puntos, "activa", r.activa);
            apiAviso(r.id == 0 ? "POST" : "PUT", r.id == 0 ? "/api/recompensas" : "/api/recompensas/" + r.id, cuerpo);
            return;
        }
        ContentValues v = new ContentValues();
        v.put("nombre", r.nombre.trim());
        v.put("descripcion", r.descripcion.trim());
        v.put("puntos", r.puntos);
        v.put("activa", r.activa ? 1 : 0);
        if (r.id == 0) {
            v.put("creada_en", Utilidades.ahora());
            escribir().insert("recompensas", null, v);
        } else {
            escribir().update("recompensas", v, "id = ?", new String[]{s(r.id)});
        }
    }

    /**
     * Canjea un premio: comprueba el saldo, crea el canje con un código LR-XXXX y descuenta los puntos.
     * Devuelve el código, o null si no hay puntos suficientes.
     */
    public String canjear(int clienteId, Recompensa r) {
        if (remoto()) {
            ApiClient.Respuesta res = ApiClient.pedir(ctx, "POST", "/api/recompensas/" + r.id + "/canjear", null);
            if (!res.ok()) {
                if (res.codigo != 409) Utilidades.toast(ctx, res.mensaje(ctx));
                return null;
            }
            Sincronizacion.descargar(ctx);
            return res.json.optString("codigo");
        }
        if (saldo(clienteId) < r.puntos) return null;
        String letras = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        Random azar = new Random();
        String codigo;
        do {
            StringBuilder sb = new StringBuilder("LR-");
            for (int i = 0; i < 4; i++) sb.append(letras.charAt(azar.nextInt(letras.length())));
            codigo = sb.toString();
        } while (numero("SELECT COUNT(*) FROM canjes WHERE codigo = ?", codigo) > 0);

        SQLiteDatabase db = escribir();
        db.beginTransaction();
        try {
            ContentValues v = new ContentValues();
            v.put("cliente_id", clienteId);
            v.put("recompensa_id", r.id);
            v.put("puntos", r.puntos);
            v.put("codigo", codigo);
            v.put("estado", "pendiente");
            v.put("creado_en", Utilidades.ahora());
            long canjeId = db.insertOrThrow("canjes", null, v);
            ContentValues m = new ContentValues();
            m.put("cliente_id", clienteId);
            m.put("canje_id", canjeId);
            m.put("puntos", -r.puntos);
            m.put("motivo", r.nombre);
            m.put("fecha", Utilidades.hoy());
            db.insertOrThrow("movimientos_puntos", null, m);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return codigo;
    }

    /**
     * Cada elemento: {id, codigo, premio, cliente, fecha, estado}. clienteId 0 = todos (admin)
     */
    public ArrayList<String[]> canjes(int clienteId, String busquedaCodigo) {
        ArrayList<String[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT k.id, k.codigo, r.nombre, u.nombre || ' ' || u.apellidos, k.creado_en, k.estado "
                        + "FROM canjes k JOIN recompensas r ON r.id = k.recompensa_id JOIN clientes cl ON cl.id = k.cliente_id "
                        + "JOIN usuarios u ON u.id = cl.usuario_id WHERE (CAST(? AS INTEGER) = 0 OR k.cliente_id = ?) AND lower(k.codigo) LIKE ? "
                        + "ORDER BY k.id DESC",
                new String[]{s(clienteId), s(clienteId), "%" + busquedaCodigo.trim().toLowerCase(Locale.ROOT) + "%"});
        while (c.moveToNext()) {
            lista.add(new String[]{c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)});
        }
        c.close();
        return lista;
    }

    /**
     * Marca un canje como entregado.
     * @param canjeId id del canje
     */
    public void marcarEntregado(int canjeId) {
        if (remoto()) {
            apiAviso("POST", "/api/canjes/" + canjeId + "/entregado", null);
            return;
        }
        escribir().execSQL("UPDATE canjes SET estado = 'entregado' WHERE id = ?", new Object[]{canjeId});
    }

    // ==================================================================
    // NUTRICIÓN
    // ==================================================================

    /**
     * Vínculo vivo del cliente: {vinculoId, nutricionistaId, estado} o null
     */
    public int[] vinculoDeCliente(int clienteId) {
        Cursor c = leer().rawQuery("SELECT id, nutricionista_id, estado = 'activo' FROM vinculos_nutricion "
                + "WHERE cliente_id = ? AND estado <> 'finalizado' ORDER BY id DESC LIMIT 1", new String[]{s(clienteId)});
        int[] v = c.moveToFirst() ? new int[]{c.getInt(0), c.getInt(1), c.getInt(2)} : null;
        c.close();
        return v;
    }

    /**
     * Solicitud del cliente (activar = false) o asignación directa (activar = true).
     * Termina el vínculo anterior para respetar "un nutricionista a la vez".
     */
    public void vincularNutricionista(int clienteId, int nutriId, boolean activar) {
        if (remoto()) {
            if (activar) apiAviso("POST", "/api/admin/vinculos", json("clienteId", clienteId, "nutricionistaId", nutriId));
            else apiAviso("POST", "/api/nutricion/vinculo", json("nutricionistaId", nutriId));
            return;
        }
        SQLiteDatabase db = escribir();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE vinculos_nutricion SET estado = 'finalizado', fin = ? WHERE cliente_id = ? AND estado <> 'finalizado'",
                    new Object[]{Utilidades.hoy(), clienteId});
            ContentValues v = new ContentValues();
            v.put("cliente_id", clienteId);
            v.put("nutricionista_id", nutriId);
            v.put("estado", activar ? "activo" : "solicitado");
            v.put("inicio", Utilidades.hoy());
            v.put("creado_en", Utilidades.ahora());
            db.insertOrThrow("vinculos_nutricion", null, v);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        int usuarioNutri = numero("SELECT usuario_id FROM nutricionistas WHERE id = ?", s(nutriId));
        Usuario cliente = buscarCliente(clienteId);
        if (!activar && cliente != null) {
            notificar(usuarioNutri, "Nueva solicitud", cliente.nombreCompleto() + " quiere empezar un seguimiento contigo.", "info");
        }
    }

    /**
     * El nutricionista acepta la solicitud de un cliente.
     * @param vinculoId id del vínculo
     */
    public void aceptarVinculo(int vinculoId) {
        if (remoto()) {
            apiAviso("POST", "/api/nutricion/vinculos/" + vinculoId + "/aceptar", null);
            return;
        }
        escribir().execSQL("UPDATE vinculos_nutricion SET estado = 'activo' WHERE id = ?", new Object[]{vinculoId});
    }

    /**
     * Clientes vinculados a un nutricionista: {vinculoId, clienteId, estado}
     */
    public ArrayList<String[]> vinculosDeNutri(int nutriId, boolean soloActivos) {
        ArrayList<String[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT v.id, v.cliente_id, v.estado FROM vinculos_nutricion v "
                + "JOIN clientes cl ON cl.id = v.cliente_id JOIN usuarios u ON u.id = cl.usuario_id "
                + "WHERE v.nutricionista_id = ? AND " + (soloActivos ? "v.estado = 'activo'" : "v.estado <> 'finalizado'")
                + " ORDER BY u.nombre", new String[]{s(nutriId)});
        while (c.moveToNext()) lista.add(new String[]{c.getString(0), c.getString(1), c.getString(2)});
        c.close();
        return lista;
    }

    /**
     * Dietas creadas por un nutricionista.
     * @param nutriId id del nutricionista
     * @param soloActivas true para quitar las archivadas
     * @return sus dietas
     */
    public ArrayList<Dieta> dietasDeNutri(int nutriId, boolean soloActivas) {
        ArrayList<Dieta> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT id, nutricionista_id, nombre, objetivo, observaciones, estado FROM dietas "
                + "WHERE (CAST(? AS INTEGER) = 0 OR nutricionista_id = ?) " + (soloActivas ? "AND estado = 'activa' " : "") + "ORDER BY id",
                new String[]{s(nutriId), s(nutriId)});
        while (c.moveToNext()) lista.add(leerDieta(c));
        c.close();
        return lista;
    }

    private Dieta leerDieta(Cursor c) {
        Dieta d = new Dieta();
        d.id = c.getInt(0);
        d.nutricionistaId = c.getInt(1);
        d.nombre = c.getString(2);
        d.objetivo = c.getString(3);
        d.observaciones = c.getString(4);
        d.estado = c.getString(5);
        return d;
    }

    /**
     * Busca una dieta.
     * @param id id de la dieta
     * @return la dieta o null
     */
    public Dieta buscarDieta(int id) {
        Cursor c = leer().rawQuery("SELECT id, nutricionista_id, nombre, objetivo, observaciones, estado FROM dietas WHERE id = ?",
                new String[]{s(id)});
        Dieta d = c.moveToFirst() ? leerDieta(c) : null;
        c.close();
        return d;
    }

    /**
     * Crea (si el id es 0) o modifica una dieta.
     * @param d dieta con los datos del formulario
     */
    public void guardarDieta(Dieta d) {
        if (remoto()) {
            JSONObject cuerpo = json("nombre", d.nombre.trim(), "objetivo", d.objetivo.trim(), "observaciones", d.observaciones.trim(), "estado", d.estado);
            apiAviso(d.id == 0 ? "POST" : "PUT", d.id == 0 ? "/api/dietas" : "/api/dietas/" + d.id, cuerpo);
            return;
        }
        ContentValues v = new ContentValues();
        v.put("nutricionista_id", d.nutricionistaId);
        v.put("nombre", d.nombre.trim());
        v.put("objetivo", d.objetivo.trim());
        v.put("observaciones", d.observaciones.trim());
        v.put("estado", d.estado);
        if (d.id == 0) {
            v.put("creada_en", Utilidades.ahora());
            escribir().insert("dietas", null, v);
        } else {
            escribir().update("dietas", v, "id = ?", new String[]{s(d.id)});
        }
    }

    /**
     * Comidas de una dieta ordenadas por día y momento.
     * @param dietaId id de la dieta
     * @return sus comidas
     */
    public ArrayList<Comida> comidasDeDieta(int dietaId) {
        ArrayList<Comida> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT id, dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones FROM dieta_comidas "
                + "WHERE dieta_id = ? ORDER BY dia_semana, CASE momento WHEN 'Desayuno' THEN 1 WHEN 'Media mañana' THEN 2 "
                + "WHEN 'Comida' THEN 3 WHEN 'Merienda' THEN 4 ELSE 5 END", new String[]{s(dietaId)});
        while (c.moveToNext()) {
            Comida k = new Comida();
            k.id = c.getInt(0);
            k.dietaId = c.getInt(1);
            k.diaSemana = c.getInt(2);
            k.momento = c.getString(3);
            k.alimentos = c.getString(4);
            k.cantidades = c.getString(5);
            k.indicaciones = c.getString(6);
            lista.add(k);
        }
        c.close();
        return lista;
    }

    /**
     * Crea (si el id es 0) o modifica una comida de una dieta.
     * @param k comida con los datos del formulario
     */
    public void guardarComida(Comida k) {
        if (remoto()) {
            JSONObject cuerpo = json("diaSemana", k.diaSemana, "momento", k.momento, "alimentos", k.alimentos.trim(),
                    "cantidades", k.cantidades.trim(), "indicaciones", k.indicaciones.trim());
            String ruta = "/api/dietas/" + k.dietaId + "/comidas";
            apiAviso(k.id == 0 ? "POST" : "PUT", k.id == 0 ? ruta : ruta + "/" + k.id, cuerpo);
            return;
        }
        ContentValues v = new ContentValues();
        v.put("dieta_id", k.dietaId);
        v.put("dia_semana", k.diaSemana);
        v.put("momento", k.momento);
        v.put("alimentos", k.alimentos.trim());
        v.put("cantidades", k.cantidades.trim());
        v.put("indicaciones", k.indicaciones.trim());
        if (k.id == 0) escribir().insert("dieta_comidas", null, v);
        else escribir().update("dieta_comidas", v, "id = ?", new String[]{s(k.id)});
    }

    /**
     * Borra una comida de una dieta.
     * @param id id de la comida
     */
    public void borrarComida(int id) {
        if (remoto()) {
            apiAviso("DELETE", "/api/dietas/" + numero("SELECT dieta_id FROM dieta_comidas WHERE id = ?", s(id)) + "/comidas/" + id, null);
            return;
        }
        escribir().delete("dieta_comidas", "id = ?", new String[]{s(id)});
    }

    /**
     * Asigna una dieta: la anterior pasa a "finalizada" (solo puede haber una vigente)
     */
    public void asignarDieta(int clienteId, int nutriId, int dietaId) {
        if (remoto()) {
            boolean admin = Utilidades.usuarioLogado != null && Utilidades.usuarioLogado.esAdmin();
            apiAviso("POST", admin ? "/api/admin/asignaciones" : "/api/dietas/asignar", json("clienteId", clienteId, "dietaId", dietaId));
            return;
        }
        SQLiteDatabase db = escribir();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE asignaciones_dieta SET estado = 'finalizada', fecha_fin = ? WHERE cliente_id = ? AND estado = 'vigente'",
                    new Object[]{Utilidades.hoy(), clienteId});
            ContentValues v = new ContentValues();
            v.put("cliente_id", clienteId);
            v.put("nutricionista_id", nutriId);
            v.put("dieta_id", dietaId);
            v.put("fecha_inicio", Utilidades.hoy());
            v.put("estado", "vigente");
            v.put("creada_en", Utilidades.ahora());
            db.insertOrThrow("asignaciones_dieta", null, v);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        notificar(usuarioDeCliente(clienteId), "Nueva dieta", "Tu nutricionista te ha asignado un plan nuevo.", "info");
    }

    /**
     * Dieta vigente del cliente (con el id de la asignación) o null
     */
    public Dieta dietaVigente(int clienteId) {
        Cursor c = leer().rawQuery("SELECT d.id, d.nutricionista_id, d.nombre, d.objetivo, d.observaciones, d.estado, a.id, a.fecha_inicio "
                + "FROM asignaciones_dieta a JOIN dietas d ON d.id = a.dieta_id WHERE a.cliente_id = ? AND a.estado = 'vigente'",
                new String[]{s(clienteId)});
        Dieta d = null;
        if (c.moveToFirst()) {
            d = leerDieta(c);
            d.asignacionId = c.getInt(6);
            d.fechaInicio = c.getString(7);
        }
        c.close();
        return d;
    }

    /**
     * Comprueba si el cliente ha marcado una comida como hecha ese día.
     * @param asignacionId id de la asignación de dieta
     * @param comidaId id de la comida
     * @param fecha día (yyyy-MM-dd)
     * @return true si está marcada
     */
    public boolean comidaCumplida(int asignacionId, int comidaId, String fecha) {
        return numero("SELECT COUNT(*) FROM cumplimiento_dieta WHERE asignacion_id = ? AND comida_id = ? AND fecha = ? AND cumplida = 1",
                s(asignacionId), s(comidaId), fecha) > 0;
    }

    /**
     * Marca o desmarca una comida de la dieta como hecha.
     * @param asignacionId id de la asignación de dieta
     * @param comidaId id de la comida
     * @param fecha día (yyyy-MM-dd)
     * @param cumplida true para marcarla, false para quitarla
     */
    public void marcarCumplimiento(int asignacionId, int comidaId, String fecha, boolean cumplida) {
        if (remoto()) {
            apiAviso("PUT", "/api/nutricion/cumplimiento", json("comidaId", comidaId, "fecha", fecha, "cumplida", cumplida));
            return;
        }
        // Si ya existe la fila se actualiza; si no, se inserta (UNIQUE asignacion + comida + fecha)
        ContentValues v = new ContentValues();
        v.put("cumplida", cumplida ? 1 : 0);
        int cambiadas = escribir().update("cumplimiento_dieta", v, "asignacion_id = ? AND comida_id = ? AND fecha = ?",
                new String[]{s(asignacionId), s(comidaId), fecha});
        if (cambiadas == 0) {
            v.put("asignacion_id", asignacionId);
            v.put("comida_id", comidaId);
            v.put("fecha", fecha);
            v.put("comentario", "");
            escribir().insert("cumplimiento_dieta", null, v);
        }
    }

    /**
     * Comidas del plan para un día de la semana y cuántas se han cumplido una fecha concreta
     */
    public int[] cumplimientoDia(int asignacionId, int dietaId, String fecha) {
        int previstas = numero("SELECT COUNT(*) FROM dieta_comidas WHERE dieta_id = ? AND dia_semana = ?",
                s(dietaId), s(Utilidades.diaSemanaDe(fecha)));
        int hechas = numero("SELECT COUNT(*) FROM cumplimiento_dieta k JOIN dieta_comidas m ON m.id = k.comida_id "
                        + "WHERE k.asignacion_id = ? AND k.fecha = ? AND k.cumplida = 1 AND m.dia_semana = ?",
                s(asignacionId), fecha, s(Utilidades.diaSemanaDe(fecha)));
        return new int[]{previstas, hechas};
    }

    /**
     * Porcentaje que ve el cliente (comidas cumplidas / comidas del plan)
     */
    public int porcentajePlan(Dieta d) {
        int total = numero("SELECT COUNT(*) FROM dieta_comidas WHERE dieta_id = ?", s(d.id));
        int hechas = numero("SELECT COUNT(*) FROM cumplimiento_dieta WHERE asignacion_id = ? AND cumplida = 1", s(d.asignacionId));
        return total == 0 ? 0 : Math.min(100, Math.round(hechas * 100f / total));
    }

    /**
     * Diario: {id, fecha, momento, alimentos, cantidades, comentario}
     */
    public ArrayList<String[]> diario(int clienteId, int limite) {
        ArrayList<String[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT id, fecha, momento, alimentos, cantidades, comentario FROM diario_comidas "
                + "WHERE cliente_id = ? ORDER BY fecha DESC, id DESC LIMIT " + limite, new String[]{s(clienteId)});
        while (c.moveToNext()) {
            lista.add(new String[]{c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)});
        }
        c.close();
        return lista;
    }

    /**
     * Apunta una comida en el diario del cliente.
     * @param clienteId id del cliente
     * @param fecha día (yyyy-MM-dd)
     * @param momento desayuno, almuerzo, comida, merienda o cena
     * @param alimentos qué ha comido
     * @param cantidades cuánto
     * @param comentario comentario opcional
     */
    public void guardarDiario(int clienteId, String fecha, String momento, String alimentos, String cantidades, String comentario) {
        if (remoto()) {
            apiAviso("POST", "/api/nutricion/diario", json("fecha", fecha, "momento", momento, "alimentos", alimentos.trim(),
                    "cantidades", cantidades.trim(), "comentario", comentario.trim()));
            return;
        }
        ContentValues v = new ContentValues();
        v.put("cliente_id", clienteId);
        v.put("fecha", fecha);
        v.put("momento", momento);
        v.put("alimentos", alimentos.trim());
        v.put("cantidades", cantidades.trim());
        v.put("comentario", comentario.trim());
        v.put("creada_en", Utilidades.ahora());
        escribir().insert("diario_comidas", null, v);
    }

    /**
     * Borra una anotación del diario.
     * @param id id de la anotación
     */
    public void borrarDiario(int id) {
        if (remoto()) {
            apiAviso("DELETE", "/api/nutricion/diario/" + id, null);
            return;
        }
        escribir().delete("diario_comidas", "id = ?", new String[]{s(id)});
    }

    /**
     * Fecha de la última anotación del diario de un cliente.
     * @param clienteId id del cliente
     * @return la fecha o "" si nunca ha anotado
     */
    public String ultimoDiario(int clienteId) {
        return texto("SELECT MAX(fecha) FROM diario_comidas WHERE cliente_id = ?", s(clienteId));
    }

    /**
     * Comentarios: {fecha, comentario}
     */
    public ArrayList<String[]> seguimientos(int clienteId, int nutriId) {
        ArrayList<String[]> lista = new ArrayList<>();
        Cursor c = leer().rawQuery("SELECT creado_en, comentario FROM seguimientos_nutricion WHERE cliente_id = ? "
                + "AND (CAST(? AS INTEGER) = 0 OR nutricionista_id = ?) ORDER BY creado_en DESC, id DESC", new String[]{s(clienteId), s(nutriId), s(nutriId)});
        while (c.moveToNext()) lista.add(new String[]{c.getString(0), c.getString(1)});
        c.close();
        return lista;
    }

    /**
     * Guarda un comentario del nutricionista sobre un cliente.
     * @param clienteId id del cliente
     * @param nutriId id del nutricionista
     * @param comentario texto del seguimiento
     */
    public void guardarSeguimiento(int clienteId, int nutriId, String comentario) {
        if (remoto()) {
            apiAviso("POST", "/api/nutricion/seguimientos", json("clienteId", clienteId, "comentario", comentario.trim()));
            return;
        }
        ContentValues v = new ContentValues();
        v.put("cliente_id", clienteId);
        v.put("nutricionista_id", nutriId);
        v.put("comentario", comentario.trim());
        v.put("creado_en", Utilidades.ahora());
        escribir().insert("seguimientos_nutricion", null, v);
        notificar(usuarioDeCliente(clienteId), "Nuevo comentario", "Tu nutricionista ha añadido un comentario de seguimiento.", "info");
    }

    // ==================================================================
    // CONFIGURACIÓN Y DATOS DE DEMOSTRACIÓN
    // ==================================================================

    /**
     * Lee un dato del centro de la tabla configuracion.
     * @param clave nombre del dato
     * @return su valor o ""
     */
    public String config(String clave) {
        return texto("SELECT valor FROM configuracion WHERE clave = ?", clave);
    }

    /**
     * Vuelve a los datos de ejemplo (Configuración → Restablecer datos).
     */
    public void reiniciarDatos() {
        if (remoto()) {
            // La API vuelve a los datos de ejemplo y cierra todas las sesiones; aquí se hace lo mismo con la copia local
            apiAviso("POST", "/api/admin/restablecer", null);
            ApiClient.guardarToken(ctx, "");
        }
        helper.reiniciar();
    }
}
