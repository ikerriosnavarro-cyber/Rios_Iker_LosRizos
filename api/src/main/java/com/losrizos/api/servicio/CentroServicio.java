package com.losrizos.api.servicio;

import static com.losrizos.api.servicio.AuthServicio.n;

import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;
import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.error.ErrorApi;

/**
 * Actividades, salas, horario de clases, configuración del centro y estadísticas.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class CentroServicio {

    /** Clase con los nombres de actividad, monitor y sala y las plazas ocupadas (SELECT_CLASE de la app). */
    static final String SELECT_CLASE = "SELECT c.id, c.actividad_id, c.monitor_id, c.sala_id, c.dia_semana, c.hora_inicio, c.hora_fin, "
            + "c.fecha, c.capacidad, a.nombre AS actividad, u.nombre || ' ' || u.apellidos AS monitor, s.nombre AS sala, a.imagen, a.nivel, "
            + "(SELECT COUNT(*) FROM reservas r WHERE r.clase_id = c.id AND r.estado <> 'cancelada') AS ocupadas, "
            + "(SELECT COUNT(*) FROM espera e WHERE e.clase_id = c.id) AS en_espera, a.descripcion, a.duracion "
            + "FROM clases c JOIN actividades a ON a.id = c.actividad_id "
            + "JOIN monitores m ON m.id = c.monitor_id JOIN usuarios u ON u.id = m.usuario_id "
            + "JOIN salas s ON s.id = c.sala_id ";

    private final Bd bd;
    private final SemanaServicio semana;
    private final CorreoServicio correos;

    /**
     * @param bd base de datos
     * @param semana para pasar a la semana nueva antes de enseñar el horario
     * @param correos para avisar a los clientes cuando se borra su clase
     */
    public CentroServicio(Bd bd, SemanaServicio semana, CorreoServicio correos) {
        this.bd = bd;
        this.semana = semana;
        this.correos = correos;
    }

    /**
     * Antes de borrar clases, prepara el correo de "clase cancelada" para los clientes que tenían plaza.
     * Los datos se leen ahora (después ya no estarán) y el correo sale cuando se guarda el borrado.
     * @param where condición sobre la tabla clases (c), por ejemplo "c.id = ?"
     * @param id el valor de la condición
     */
    private void avisarClasesCanceladas(String where, long id) {
        for (Map<String, Object> r : bd.lista("SELECT r.cliente_id, r.clase_id FROM reservas r JOIN clases c ON c.id = r.clase_id "
                + "WHERE r.estado = 'confirmada' AND " + where, id)) {
            correos.avisar(CorreoServicio.Tipo.CLASE_CANCELADA, ReservaServicio.num(r, "clienteId"), ReservaServicio.num(r, "claseId"), 0);
        }
    }

    // ---------------------------------------------------------------- actividades

    /** @return el catálogo de actividades */
    public List<Map<String, Object>> actividades() {
        return bd.lista("SELECT * FROM actividades ORDER BY id");
    }

    /**
     * @param id actividad
     * @return la actividad
     */
    public Map<String, Object> actividad(long id) {
        Map<String, Object> a = bd.una("SELECT * FROM actividades WHERE id = ?", id);
        if (a == null) throw ErrorApi.noExiste("Esa actividad no existe.");
        return a;
    }

    /**
     * Crea (id 0) o modifica una actividad. Si cambia la duración, recalcula la hora de fin de sus clases.
     * @param id actividad (0 = nueva)
     * @param p datos
     * @return la actividad guardada
     */
    @Transactional
    public Map<String, Object> guardarActividad(long id, Peticiones.Actividad p) {
        String estado = p.estado() == null || p.estado().isBlank() ? "activo" : p.estado();
        if (id == 0) {
            id = bd.insertar("INSERT INTO actividades (nombre, descripcion, duracion, capacidad_maxima, nivel, imagen, estado) "
                    + "VALUES (?,?,?,?,?,?,?) RETURNING id", p.nombre().trim(), n(p.descripcion()), p.duracion(), p.capacidadMaxima(),
                    p.nivel(), n(p.imagen()), estado);
        } else {
            actividad(id);
            for (Map<String, Object> c : bd.lista("SELECT id, hora_inicio FROM clases WHERE actividad_id = ?", id)) {
                LocalTime inicio = LocalTime.parse((String) c.get("horaInicio"));
                if (!inicio.plusMinutes(p.duracion()).isAfter(inicio)) {
                    throw ErrorApi.datos("Con esa duración alguna clase acabaría después de medianoche.");
                }
            }
            bd.ejecutar("UPDATE actividades SET nombre = ?, descripcion = ?, duracion = ?, capacidad_maxima = ?, nivel = ?, imagen = ?, "
                    + "estado = ? WHERE id = ?", p.nombre().trim(), n(p.descripcion()), p.duracion(), p.capacidadMaxima(), p.nivel(),
                    n(p.imagen()), estado, id);
            bd.ejecutar("UPDATE clases SET hora_fin = hora_inicio + make_interval(mins => ?) WHERE actividad_id = ?", p.duracion(), id);
        }
        return actividad(id);
    }

    /** @param id actividad que se borra (con sus clases y reservas, por CASCADE) */
    @Transactional
    public void borrarActividad(long id) {
        avisarClasesCanceladas("c.actividad_id = ?", id);
        if (bd.ejecutar("DELETE FROM actividades WHERE id = ?", id) == 0) throw ErrorApi.noExiste("Esa actividad no existe.");
    }

    // ---------------------------------------------------------------- salas

    /** @return las salas con cuántas clases tiene cada una */
    public List<Map<String, Object>> salas() {
        return bd.lista("SELECT s.*, (SELECT COUNT(*) FROM clases c WHERE c.sala_id = s.id) AS clases FROM salas s ORDER BY s.id");
    }

    /**
     * @param id sala
     * @return la sala
     */
    public Map<String, Object> sala(long id) {
        Map<String, Object> s = bd.una("SELECT * FROM salas WHERE id = ?", id);
        if (s == null) throw ErrorApi.noExiste("Esa sala no existe.");
        return s;
    }

    /**
     * Crea (id 0) o modifica una sala.
     * @param id sala
     * @param p datos
     * @return la sala guardada
     */
    public Map<String, Object> guardarSala(long id, Peticiones.Sala p) {
        String estado = p.estado() == null || p.estado().isBlank() ? "activo" : p.estado();
        if (id == 0) {
            id = bd.insertar("INSERT INTO salas (nombre, capacidad, ubicacion, equipamiento, estado) VALUES (?,?,?,?,?) RETURNING id",
                    p.nombre().trim(), p.capacidad(), n(p.ubicacion()), n(p.equipamiento()), estado);
        } else {
            sala(id);
            bd.ejecutar("UPDATE salas SET nombre = ?, capacidad = ?, ubicacion = ?, equipamiento = ?, estado = ? WHERE id = ?",
                    p.nombre().trim(), p.capacidad(), n(p.ubicacion()), n(p.equipamiento()), estado, id);
        }
        return sala(id);
    }

    /** @param id sala que se borra (y sus clases) */
    @Transactional
    public void borrarSala(long id) {
        avisarClasesCanceladas("c.sala_id = ?", id);
        if (bd.ejecutar("DELETE FROM salas WHERE id = ?", id) == 0) throw ErrorApi.noExiste("Esa sala no existe.");
    }

    // ---------------------------------------------------------------- clases

    /**
     * Horario de la semana con filtros (0 o vacío = sin filtro).
     * @param dia 1 a 7
     * @param actividadId actividad
     * @param monitorId monitor
     * @param texto búsqueda por nombre de actividad
     * @return las clases ordenadas por día y hora
     */
    public List<Map<String, Object>> clases(int dia, long actividadId, long monitorId, String texto) {
        semana.actualizar();
        return bd.lista(SELECT_CLASE + "WHERE (CAST(? AS INTEGER) = 0 OR c.dia_semana = ?) AND (CAST(? AS BIGINT) = 0 OR c.actividad_id = ?) "
                        + "AND (CAST(? AS BIGINT) = 0 OR c.monitor_id = ?) AND lower(a.nombre) LIKE ? ORDER BY c.dia_semana, c.hora_inicio",
                dia, dia, actividadId, actividadId, monitorId, monitorId,
                "%" + (texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT)) + "%");
    }

    /**
     * @param id clase
     * @return la clase con sus plazas ocupadas
     */
    public Map<String, Object> clase(long id) {
        Map<String, Object> c = bd.una(SELECT_CLASE + "WHERE c.id = ?", id);
        if (c == null) throw ErrorApi.noExiste("Esa clase no existe.");
        return c;
    }

    /**
     * Guarda una clase. No deja que el mismo monitor o la misma sala tengan dos clases que se pisen,
     * ni clases que pasen de medianoche (Consultas.guardarClase).
     * @param id clase (0 = nueva)
     * @param p datos
     * @return la clase guardada
     */
    @Transactional
    public Map<String, Object> guardarClase(long id, Peticiones.Clase p) {
        if (id != 0) clase(id);
        long duracion = bd.numero("SELECT duracion FROM actividades WHERE id = ?", p.actividadId());
        if (duracion == 0) throw ErrorApi.datos("La actividad elegida no existe.");
        if (bd.numero("SELECT COUNT(*) FROM monitores WHERE id = ?", p.monitorId()) == 0) throw ErrorApi.datos("El monitor elegido no existe.");
        if (bd.numero("SELECT COUNT(*) FROM salas WHERE id = ?", p.salaId()) == 0) throw ErrorApi.datos("La sala elegida no existe.");
        LocalTime inicio = p.horaInicio().withSecond(0).withNano(0);
        LocalTime fin = inicio.plusMinutes(duracion);
        if (!fin.isAfter(inicio)) throw ErrorApi.datos("La clase no puede acabar después de medianoche.");

        // Dos clases se pisan si una empieza antes de que acabe la otra
        String pisa = "SELECT COUNT(*) FROM clases WHERE id <> ? AND dia_semana = ? AND hora_inicio < ? AND hora_fin > ? AND ";
        if (bd.numero(pisa + "monitor_id = ?", id, p.diaSemana(), fin, inicio, p.monitorId()) > 0) {
            throw ErrorApi.conflicto("El monitor ya tiene otra clase a esa hora.");
        }
        if (bd.numero(pisa + "sala_id = ?", id, p.diaSemana(), fin, inicio, p.salaId()) > 0) {
            throw ErrorApi.conflicto("La sala ya está ocupada a esa hora.");
        }
        if (id == 0) {
            id = bd.insertar("INSERT INTO clases (actividad_id, monitor_id, sala_id, dia_semana, hora_inicio, hora_fin, fecha, capacidad) "
                    + "VALUES (?,?,?,?,?,?,?,?) RETURNING id", p.actividadId(), p.monitorId(), p.salaId(), p.diaSemana(), inicio, fin,
                    Fechas.fechaDeDia(p.diaSemana()), p.capacidad());
        } else {
            bd.ejecutar("UPDATE clases SET actividad_id = ?, monitor_id = ?, sala_id = ?, dia_semana = ?, hora_inicio = ?, hora_fin = ?, "
                    + "fecha = ?, capacidad = ? WHERE id = ?", p.actividadId(), p.monitorId(), p.salaId(), p.diaSemana(), inicio, fin,
                    Fechas.fechaDeDia(p.diaSemana()), p.capacidad(), id);
        }
        return clase(id);
    }

    /** @param id clase que se borra (con sus reservas): a los que tenían plaza les llega un correo */
    @Transactional
    public void borrarClase(long id) {
        avisarClasesCanceladas("c.id = ?", id);
        if (bd.ejecutar("DELETE FROM clases WHERE id = ?", id) == 0) throw ErrorApi.noExiste("Esa clase no existe.");
    }

    // ---------------------------------------------------------------- configuración

    /** @return los datos del centro (nombre, correo, teléfono, horario y semana) */
    public Map<String, Object> configuracion() {
        Map<String, Object> m = new LinkedHashMap<>();
        for (Map<String, Object> f : bd.lista("SELECT clave, valor FROM configuracion ORDER BY clave")) m.put((String) f.get("clave"), f.get("valor"));
        return m;
    }

    /**
     * Guarda los datos del centro. "semana" no se puede tocar a mano.
     * @param datos clave → valor
     * @return la configuración guardada
     */
    @Transactional
    public Map<String, Object> guardarConfiguracion(Map<String, String> datos) {
        for (var e : datos.entrySet()) {
            if (!List.of("nombre", "correo", "telefono", "horario").contains(e.getKey())) {
                throw ErrorApi.datos("No se puede cambiar el dato '" + e.getKey() + "'.");
            }
            if (e.getValue() == null || e.getValue().isBlank() || e.getValue().length() > 120) {
                throw ErrorApi.datos("El dato '" + e.getKey() + "' no puede estar vacío ni pasar de 120 caracteres.");
            }
            bd.ejecutar("INSERT INTO configuracion (clave, valor) VALUES (?, ?) ON CONFLICT (clave) DO UPDATE SET valor = EXCLUDED.valor",
                    e.getKey(), e.getValue().trim());
        }
        return configuracion();
    }

    // ---------------------------------------------------------------- estadísticas

    /** @return los números de la pantalla de inicio y estadísticas del administrador */
    public Map<String, Object> estadisticas() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clientesActivos", bd.numero("SELECT COUNT(*) FROM clientes c JOIN usuarios u ON u.id = c.usuario_id WHERE u.estado = 'activo'"));
        m.put("monitoresActivos", bd.numero("SELECT COUNT(*) FROM monitores m JOIN usuarios u ON u.id = m.usuario_id WHERE u.estado = 'activo'"));
        m.put("clasesSemana", bd.numero("SELECT COUNT(*) FROM clases"));
        m.put("reservasActivas", bd.numero("SELECT COUNT(*) FROM reservas r JOIN clases c ON c.id = r.clase_id "
                + "WHERE r.estado = 'confirmada' AND c.fecha >= ?", Fechas.fechaDeDia(1)));
        m.put("enEspera", bd.numero("SELECT COUNT(*) FROM espera"));
        m.put("ocupacionMedia", bd.numero("SELECT COALESCE(ROUND(AVG(ocupadas * 100.0 / capacidad)), 0) FROM (SELECT c.capacidad, "
                + "(SELECT COUNT(*) FROM reservas r WHERE r.clase_id = c.id AND r.estado <> 'cancelada') AS ocupadas FROM clases c) t"));
        m.put("canjesPendientes", bd.numero("SELECT COUNT(*) FROM canjes WHERE estado = 'pendiente'"));
        m.put("porActividad", bd.lista("SELECT a.nombre AS actividad, COUNT(r.id) AS reservas FROM actividades a "
                + "LEFT JOIN clases c ON c.actividad_id = a.id LEFT JOIN reservas r ON r.clase_id = c.id AND r.estado <> 'cancelada' "
                + "GROUP BY a.id, a.nombre ORDER BY reservas DESC, a.nombre"));
        m.put("porDia", bd.lista("SELECT c.dia_semana AS dia, COUNT(r.id) AS reservas FROM clases c "
                + "LEFT JOIN reservas r ON r.clase_id = c.id AND r.estado <> 'cancelada' GROUP BY c.dia_semana ORDER BY c.dia_semana"));
        return m;
    }
}
