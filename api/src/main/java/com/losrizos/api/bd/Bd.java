package com.losrizos.api.bd;

import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Atajos para hacer consultas con JdbcClient, parecidos a los de Consultas.java en la app
 * ({@code numero}, {@code texto}...).
 * <p>Las filas se devuelven como mapas listos para pasar a JSON. Aquí se arreglan dos cosas
 * para que el móvil reciba lo mismo que tenía en SQLite:</p>
 * <ul>
 *   <li>los nombres de columna pasan de snake_case a camelCase (hora_inicio → horaInicio)</li>
 *   <li>las fechas y horas pasan a texto: "yyyy-MM-dd", "HH:mm" y "yyyy-MM-dd HH:mm:ss"</li>
 * </ul>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Component
public class Bd {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcClient jdbc;

    /** @param jdbc cliente JDBC que crea Spring con los datos de conexión */
    public Bd(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** @return el JdbcClient por si hace falta algo más raro */
    public JdbcClient jdbc() {
        return jdbc;
    }

    /**
     * SELECT que devuelve varias filas.
     * @param sql consulta con ? en los parámetros
     * @param args valores de los ?
     * @return lista de filas (vacía si no hay)
     */
    public List<Map<String, Object>> lista(String sql, Object... args) {
        return jdbc.sql(sql).params(args).query().listOfRows().stream().map(Bd::convertir).toList();
    }

    /**
     * SELECT de una fila.
     * @param sql consulta
     * @param args parámetros
     * @return la fila o null si no hay
     */
    public Map<String, Object> una(String sql, Object... args) {
        List<Map<String, Object>> l = lista(sql, args);
        return l.isEmpty() ? null : l.get(0);
    }

    /**
     * Primer número de la consulta (para COUNT, SUM o un id). 0 si no hay filas.
     * @param sql consulta
     * @param args parámetros
     * @return el número
     */
    public long numero(String sql, Object... args) {
        List<Object> l = jdbc.sql(sql).params(args).query().singleColumn();
        if (l.isEmpty() || l.get(0) == null) return 0;
        return ((Number) l.get(0)).longValue();
    }

    /**
     * Primer texto de la consulta ("" si no hay).
     * @param sql consulta
     * @param args parámetros
     * @return el texto
     */
    public String texto(String sql, Object... args) {
        List<Object> l = jdbc.sql(sql).params(args).query().singleColumn();
        return l.isEmpty() || l.get(0) == null ? "" : l.get(0).toString();
    }

    /**
     * INSERT, UPDATE o DELETE.
     * @param sql sentencia
     * @param args parámetros
     * @return filas afectadas
     */
    public int ejecutar(String sql, Object... args) {
        return jdbc.sql(sql).params(args).update();
    }

    /**
     * INSERT que devuelve el id nuevo (la sentencia tiene que acabar en RETURNING id).
     * @param sql sentencia
     * @param args parámetros
     * @return id creado
     */
    public long insertar(String sql, Object... args) {
        return jdbc.sql(sql).params(args).query(Long.class).single();
    }

    /** Pasa una fila de la base de datos al formato del JSON. */
    private static Map<String, Object> convertir(Map<String, Object> fila) {
        Map<String, Object> m = new LinkedHashMap<>();
        fila.forEach((k, v) -> m.put(camel(k), valor(v)));
        return m;
    }

    private static Object valor(Object v) {
        if (v instanceof java.sql.Date d) return d.toLocalDate().toString();
        if (v instanceof Time t) return t.toLocalTime().toString().substring(0, 5);
        if (v instanceof Timestamp ts) return ts.toLocalDateTime().format(FECHA_HORA);
        if (v instanceof LocalDate d) return d.toString();
        return v;
    }

    /**
     * hora_inicio → horaInicio
     * @param nombre nombre de columna
     * @return el nombre en camelCase
     */
    public static String camel(String nombre) {
        StringBuilder sb = new StringBuilder();
        boolean mayus = false;
        for (char c : nombre.toCharArray()) {
            if (c == '_') {
                mayus = true;
            } else {
                sb.append(mayus ? Character.toUpperCase(c) : c);
                mayus = false;
            }
        }
        return sb.toString();
    }
}
