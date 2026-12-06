package com.losrizos.api.servicio;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;
import com.losrizos.api.error.ErrorApi;
import com.losrizos.api.seguridad.Yo;

/**
 * Reservas y lista de espera.
 * <p>Aquí está la parte más delicada: como ahora muchos móviles reservan a la vez, antes de
 * contar las plazas se bloquea la fila de la clase con {@code SELECT ... FOR UPDATE}. Así, si dos
 * personas intentan coger la última plaza al mismo tiempo, la segunda espera a que acabe la primera
 * y ya ve la clase llena.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class ReservaServicio {

    static final String SELECT_RESERVA = "SELECT r.id, r.cliente_id, r.clase_id, r.estado, r.creada_en, "
            + "uc.nombre || ' ' || uc.apellidos AS cliente, a.nombre AS actividad, um.nombre || ' ' || um.apellidos AS monitor, "
            + "s.nombre AS sala, c.fecha, to_char(c.hora_inicio, 'HH24:MI') || ' - ' || to_char(c.hora_fin, 'HH24:MI') AS hora, "
            + "a.imagen, c.dia_semana, c.hora_inicio, c.hora_fin "
            + "FROM reservas r JOIN clientes cl ON cl.id = r.cliente_id JOIN usuarios uc ON uc.id = cl.usuario_id "
            + "JOIN clases c ON c.id = r.clase_id JOIN actividades a ON a.id = c.actividad_id "
            + "JOIN monitores m ON m.id = c.monitor_id JOIN usuarios um ON um.id = m.usuario_id "
            + "JOIN salas s ON s.id = c.sala_id ";

    private final Bd bd;
    private final Avisos avisos;
    private final CentroServicio centro;
    private final SemanaServicio semana;
    private final CorreoServicio correos;

    /**
     * @param bd base de datos
     * @param avisos notificaciones
     * @param centro para leer las clases
     * @param semana para pasar de semana
     * @param correos correo al cliente cuando consigue plaza
     */
    public ReservaServicio(Bd bd, Avisos avisos, CentroServicio centro, SemanaServicio semana, CorreoServicio correos) {
        this.bd = bd;
        this.avisos = avisos;
        this.centro = centro;
        this.semana = semana;
        this.correos = correos;
    }

    /**
     * @param clienteId cliente
     * @return sus reservas (próximas e historial)
     */
    public List<Map<String, Object>> deCliente(long clienteId) {
        semana.actualizar();
        return bd.lista(SELECT_RESERVA + "WHERE r.cliente_id = ? ORDER BY c.dia_semana, c.hora_inicio", clienteId);
    }

    /**
     * @param claseId clase
     * @return los alumnos apuntados (para el monitor)
     */
    public List<Map<String, Object>> deClase(long claseId) {
        return bd.lista(SELECT_RESERVA + "WHERE r.clase_id = ? AND r.estado <> 'cancelada' ORDER BY uc.nombre", claseId);
    }

    /**
     * Lista del administrador con filtros (0 o "" = sin filtro).
     * @param texto búsqueda por cliente
     * @param actividadId actividad
     * @param monitorId monitor
     * @param estado estado de la reserva
     * @param fecha "yyyy-MM-dd"
     * @param limite cuántas como mucho
     * @return las reservas, las últimas primero
     */
    public List<Map<String, Object>> lista(String texto, long actividadId, long monitorId, String estado, String fecha, int limite) {
        String e = estado == null ? "" : estado;
        String f = fecha == null ? "" : fecha;
        return bd.lista(SELECT_RESERVA + "WHERE lower(uc.nombre || ' ' || uc.apellidos || ' ' || uc.email) LIKE ? "
                        + "AND (CAST(? AS BIGINT) = 0 OR c.actividad_id = ?) AND (CAST(? AS BIGINT) = 0 OR c.monitor_id = ?) "
                        + "AND (? = '' OR r.estado = ?) AND (? = '' OR to_char(c.fecha, 'YYYY-MM-DD') = ?) "
                        + "ORDER BY r.creada_en DESC, r.id DESC LIMIT ?",
                "%" + (texto == null ? "" : texto.trim().toLowerCase(Locale.ROOT)) + "%", actividadId, actividadId, monitorId, monitorId,
                e, e, f, f, limite);
    }

    /**
     * Reserva una plaza (Consultas.reservar).
     * @param clienteId cliente
     * @param claseId clase
     * @return la reserva creada
     */
    @Transactional
    public Map<String, Object> reservar(long clienteId, long claseId) {
        if (bd.numero("SELECT id FROM clases WHERE id = ? FOR UPDATE", claseId) == 0) throw ErrorApi.noExiste("Esa clase no existe.");
        Map<String, Object> k = centro.clase(claseId);
        if (tieneReserva(clienteId, claseId)) throw ErrorApi.conflicto("Ya tienes una reserva en esta clase.");
        if (num(k, "ocupadas") >= num(k, "capacidad")) throw ErrorApi.conflicto("La clase está completa. Puedes apuntarte a la lista de espera.");
        long id = bd.insertar("INSERT INTO reservas (cliente_id, clase_id, estado, creada_en) VALUES (?,?,'confirmada',?) RETURNING id",
                clienteId, claseId, Fechas.ahora());
        bd.ejecutar("DELETE FROM espera WHERE cliente_id = ? AND clase_id = ?", clienteId, claseId);
        avisos.notificar(avisos.usuarioDeCliente(clienteId), "Reserva confirmada",
                "Tu reserva de " + k.get("actividad") + " ha sido confirmada.", "exito");
        long usuarioMonitor = bd.numero("SELECT usuario_id FROM monitores WHERE id = ?", k.get("monitorId"));
        avisos.notificar(usuarioMonitor, "Nuevo alumno inscrito",
                avisos.nombreCliente(clienteId) + " se ha inscrito en tu clase de " + k.get("actividad") + ".", "info");
        correos.avisar(CorreoServicio.Tipo.CONFIRMADA, clienteId, claseId, 0);
        return bd.una(SELECT_RESERVA + "WHERE r.id = ?", id);
    }

    /**
     * Cancela una reserva y, si hay alguien en la lista de espera, el primero ocupa la plaza.
     * Todo en una transacción: o se hace todo o no se hace nada.
     * @param yo quien cancela (el propio cliente o el administrador)
     * @param reservaId reserva
     * @return mensaje y, si lo hay, el cliente que ha entrado desde la lista de espera
     */
    @Transactional
    public Map<String, Object> cancelar(Yo yo, long reservaId) {
        Map<String, Object> r = bd.una("SELECT cliente_id, clase_id, estado FROM reservas WHERE id = ?", reservaId);
        if (r == null) throw ErrorApi.noExiste("Esa reserva no existe.");
        long clienteId = num(r, "clienteId"), claseId = num(r, "claseId");
        if (!yo.esAdmin() && (!yo.esCliente() || yo.perfilId() != clienteId)) throw ErrorApi.prohibido("Esa reserva no es tuya.");
        if ("cancelada".equals(r.get("estado"))) throw ErrorApi.conflicto("Esa reserva ya estaba cancelada.");
        bd.numero("SELECT id FROM clases WHERE id = ? FOR UPDATE", claseId);
        Map<String, Object> k = centro.clase(claseId);

        bd.ejecutar("UPDATE reservas SET estado = 'cancelada' WHERE id = ?", reservaId);
        avisos.notificar(avisos.usuarioDeCliente(clienteId), "Reserva cancelada",
                "Tu reserva de " + k.get("actividad") + " ha sido cancelada.", "info");
        // Correo al cliente: distinto si la ha cancelado él o el centro
        correos.avisar(yo.esAdmin() ? CorreoServicio.Tipo.CANCELADA_CENTRO : CorreoServicio.Tipo.CANCELADA, clienteId, claseId, 0);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("mensaje", "Reserva cancelada.");

        // El primero de la cola (el que se apuntó antes) pasa a tener plaza
        Map<String, Object> e = bd.una("SELECT id, cliente_id FROM espera WHERE clase_id = ? ORDER BY creada_en, id LIMIT 1", claseId);
        if (e != null) {
            long siguiente = num(e, "clienteId");
            bd.ejecutar("DELETE FROM espera WHERE id = ?", e.get("id"));
            bd.ejecutar("INSERT INTO reservas (cliente_id, clase_id, estado, creada_en) VALUES (?,?,'confirmada',?)",
                    siguiente, claseId, Fechas.ahora());
            avisos.notificar(avisos.usuarioDeCliente(siguiente), "Plaza disponible",
                    "Se ha liberado una plaza de " + k.get("actividad") + " y tu reserva está confirmada.", "exito");
            correos.avisar(CorreoServicio.Tipo.PLAZA_LIBERADA, siguiente, claseId, 0);
            res.put("mensaje", "Reserva cancelada. La plaza ha pasado al primero de la lista de espera.");
            res.put("clienteDeEspera", siguiente);
        }
        return res;
    }

    /**
     * Cambia el estado (pasar lista): confirmada, asistio o no_asistio.
     * @param yo administrador o monitor de esa clase
     * @param reservaId reserva
     * @param estado estado nuevo
     */
    public void cambiarEstado(Yo yo, long reservaId, String estado) {
        if (!List.of("confirmada", "asistio", "no_asistio").contains(estado)) {
            throw ErrorApi.datos("El estado tiene que ser confirmada, asistio o no_asistio (para cancelar usa /cancelar).");
        }
        Map<String, Object> r = bd.una("SELECT r.estado, c.monitor_id FROM reservas r JOIN clases c ON c.id = r.clase_id WHERE r.id = ?", reservaId);
        if (r == null) throw ErrorApi.noExiste("Esa reserva no existe.");
        if (yo.esMonitor() && num(r, "monitorId") != yo.perfilId()) throw ErrorApi.prohibido("Esa clase no es tuya.");
        if ("cancelada".equals(r.get("estado"))) throw ErrorApi.conflicto("No se puede cambiar una reserva cancelada.");
        bd.ejecutar("UPDATE reservas SET estado = ? WHERE id = ?", estado, reservaId);
    }

    private boolean tieneReserva(long clienteId, long claseId) {
        return bd.numero("SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND clase_id = ? AND estado <> 'cancelada'", clienteId, claseId) > 0;
    }

    // ---------------------------------------------------------------- lista de espera

    /**
     * Apunta al cliente en la lista de espera de una clase llena.
     * @param clienteId cliente
     * @param claseId clase
     * @return su posición en la cola
     */
    @Transactional
    public Map<String, Object> apuntarEspera(long clienteId, long claseId) {
        Map<String, Object> k = centro.clase(claseId);
        if (bd.numero("SELECT COUNT(*) FROM espera WHERE cliente_id = ? AND clase_id = ?", clienteId, claseId) > 0) {
            throw ErrorApi.conflicto("Ya estás en la lista de espera de esta clase.");
        }
        if (tieneReserva(clienteId, claseId)) throw ErrorApi.conflicto("Ya tienes una reserva en esta clase.");
        if (num(k, "ocupadas") < num(k, "capacidad")) throw ErrorApi.conflicto("Todavía quedan plazas: puedes reservar directamente.");
        bd.ejecutar("INSERT INTO espera (cliente_id, clase_id, creada_en) VALUES (?,?,?)", clienteId, claseId, Fechas.ahora());
        long posicion = posicion(clienteId, claseId);
        correos.avisar(CorreoServicio.Tipo.LISTA_ESPERA, clienteId, claseId, posicion);
        return Map.of("posicion", posicion, "total", bd.numero("SELECT COUNT(*) FROM espera WHERE clase_id = ?", claseId));
    }

    /**
     * @param clienteId cliente
     * @return las clases en las que está esperando, con su posición
     */
    public List<Map<String, Object>> enEspera(long clienteId) {
        List<Map<String, Object>> l = bd.lista(CentroServicio.SELECT_CLASE
                + "WHERE c.id IN (SELECT clase_id FROM espera WHERE cliente_id = ?) ORDER BY c.dia_semana, c.hora_inicio", clienteId);
        for (Map<String, Object> k : l) k.put("posicion", posicion(clienteId, num(k, "id")));
        return l;
    }

    /**
     * @param clienteId cliente
     * @param claseId clase
     */
    public void salirEspera(long clienteId, long claseId) {
        if (bd.ejecutar("DELETE FROM espera WHERE cliente_id = ? AND clase_id = ?", clienteId, claseId) == 0) {
            throw ErrorApi.noExiste("No estabas en la lista de espera de esa clase.");
        }
        correos.avisar(CorreoServicio.Tipo.SALIDA_ESPERA, clienteId, claseId, 0);
    }

    /** Posición en la cola (1 = el primero), ordenando por fecha y luego por id. */
    private long posicion(long clienteId, long claseId) {
        return bd.numero("SELECT pos FROM (SELECT cliente_id, ROW_NUMBER() OVER (ORDER BY creada_en, id) AS pos "
                + "FROM espera WHERE clase_id = ?) t WHERE cliente_id = ?", claseId, clienteId);
    }

    static long num(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return v == null ? 0 : ((Number) v).longValue();
    }
}
