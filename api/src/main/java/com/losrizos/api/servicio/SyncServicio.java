package com.losrizos.api.servicio;

import java.sql.Time;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.seguridad.Yo;

/**
 * Copia de la base de datos para el móvil (GET /api/sync).
 * <p>La app sigue leyendo de su SQLite, así que no he tenido que cambiar las 35 pantallas.
 * Cuando hay internet, la app descarga esta copia y la mete en SQLite. Cada vez que el usuario
 * guarda algo, se manda a la API y después se vuelve a descargar.</p>
 * <p>Las filas van con los nombres de columna tal cual (snake_case) y con los formatos de SQLite
 * (fechas en texto y booleanos como 0/1) para meterlas directamente. Cada rol descarga solo
 * lo que necesita y las contraseñas nunca salen de la API.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class SyncServicio {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Bd bd;
    private final SemanaServicio semana;
    private final PuntosServicio puntos;

    /**
     * @param bd base de datos
     * @param semana para pasar de semana antes de mandar los datos
     * @param puntos para dar los puntos pendientes
     */
    public SyncServicio(Bd bd, SemanaServicio semana, PuntosServicio puntos) {
        this.bd = bd;
        this.semana = semana;
        this.puntos = puntos;
    }

    /**
     * @param yo usuario que pide la copia
     * @return tabla → filas, en el orden en que hay que insertarlas
     */
    @Transactional
    public Map<String, Object> copia(Yo yo) {
        semana.actualizar();
        puntos.otorgarPuntos();
        boolean admin = yo.esAdmin(), cliente = yo.esCliente(), nutri = yo.esNutri();
        long u = yo.usuarioId(), c = cliente ? yo.perfilId() : 0;

        Map<String, Object> t = new LinkedHashMap<>();
        // El cliente no recibe el correo ni el teléfono de los demás (el correo es UNIQUE en SQLite, así que va uno inventado)
        t.put("usuarios", filas(cliente
                ? "SELECT id, CASE WHEN id = ? OR rol <> 'cliente' THEN email ELSE 'usuario' || id || '@oculto.losrizos' END AS email, "
                        + "'' AS password, rol, nombre, apellidos, CASE WHEN id = ? THEN telefono ELSE '' END AS telefono, estado FROM usuarios ORDER BY id"
                : "SELECT id, email, '' AS password, rol, nombre, apellidos, telefono, estado FROM usuarios ORDER BY id",
                cliente ? new Object[]{u, u} : new Object[0]));
        t.put("user_roles", filas("SELECT * FROM user_roles ORDER BY id"));
        t.put("clientes", filas(cliente
                ? "SELECT id, usuario_id, CASE WHEN id = ? THEN fecha_nacimiento END AS fecha_nacimiento, fecha_alta FROM clientes ORDER BY id"
                : "SELECT * FROM clientes ORDER BY id", cliente ? new Object[]{c} : new Object[0]));
        t.put("monitores", filas("SELECT * FROM monitores ORDER BY id"));
        t.put("nutricionistas", filas("SELECT * FROM nutricionistas ORDER BY id"));
        t.put("actividades", filas("SELECT * FROM actividades ORDER BY id"));
        t.put("salas", filas("SELECT * FROM salas ORDER BY id"));
        t.put("clases", filas("SELECT * FROM clases ORDER BY id"));
        // Las reservas y la espera de todos hacen falta para contar las plazas libres
        t.put("reservas", filas("SELECT * FROM reservas ORDER BY id"));
        t.put("espera", filas("SELECT * FROM espera ORDER BY id"));
        t.put("notificaciones", filas("SELECT * FROM notificaciones WHERE usuario_id = ? ORDER BY id", u));
        t.put("vinculos_nutricion", filas("SELECT * FROM vinculos_nutricion ORDER BY id"));
        t.put("dietas", filas("SELECT * FROM dietas ORDER BY id"));
        t.put("dieta_comidas", filas("SELECT * FROM dieta_comidas ORDER BY id"));
        String deQuien = admin || nutri ? "" : cliente ? "WHERE cliente_id = " + c + " " : "WHERE false ";
        t.put("asignaciones_dieta", filas("SELECT * FROM asignaciones_dieta " + deQuien + "ORDER BY id"));
        t.put("diario_comidas", filas("SELECT * FROM diario_comidas " + (cliente || nutri || admin ? deQuien : "WHERE false ") + "ORDER BY id"));
        t.put("cumplimiento_dieta", filas("SELECT k.* FROM cumplimiento_dieta k JOIN asignaciones_dieta a ON a.id = k.asignacion_id "
                + deQuien.replace("cliente_id", "a.cliente_id") + "ORDER BY k.id"));
        t.put("seguimientos_nutricion", filas("SELECT * FROM seguimientos_nutricion " + deQuien + "ORDER BY id"));
        t.put("recompensas", filas("SELECT * FROM recompensas ORDER BY id"));
        String soloSuyo = admin ? "" : cliente ? "WHERE cliente_id = " + c + " " : "WHERE false ";
        t.put("canjes", filas("SELECT * FROM canjes " + soloSuyo + "ORDER BY id"));
        t.put("movimientos_puntos", filas("SELECT * FROM movimientos_puntos " + soloSuyo + "ORDER BY id"));
        t.put("configuracion", filas("SELECT * FROM configuracion ORDER BY clave"));
        return Map.of("tablas", t);
    }

    /** Filas con los nombres de columna originales y valores como los guarda SQLite. */
    private List<Map<String, Object>> filas(String sql, Object... args) {
        return bd.jdbc().sql(sql).params(args).query().listOfRows().stream().map(f -> {
            Map<String, Object> m = new LinkedHashMap<>();
            f.forEach((k, v) -> m.put(k, sqlite(v)));
            return m;
        }).toList();
    }

    private static Object sqlite(Object v) {
        if (v instanceof Boolean b) return b ? 1 : 0;
        if (v instanceof java.sql.Date d) return d.toLocalDate().toString();
        if (v instanceof Time t) return t.toLocalTime().toString().substring(0, 5);
        if (v instanceof Timestamp ts) return ts.toLocalDateTime().format(FECHA_HORA);
        return v;
    }
}
