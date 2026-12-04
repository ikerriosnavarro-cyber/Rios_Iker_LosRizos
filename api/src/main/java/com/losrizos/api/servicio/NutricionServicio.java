package com.losrizos.api.servicio;

import static com.losrizos.api.servicio.AuthServicio.n;
import static com.losrizos.api.servicio.ReservaServicio.num;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;
import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.error.ErrorApi;

/**
 * Parte de nutrición: vínculos cliente-nutricionista, dietas, comidas, asignaciones,
 * cumplimiento, diario y seguimiento.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class NutricionServicio {

    private static final String ORDEN_MOMENTO = "CASE momento WHEN 'Desayuno' THEN 1 WHEN 'Media mañana' THEN 2 "
            + "WHEN 'Comida' THEN 3 WHEN 'Merienda' THEN 4 ELSE 5 END";

    private final Bd bd;
    private final Avisos avisos;

    /**
     * @param bd base de datos
     * @param avisos notificaciones
     */
    public NutricionServicio(Bd bd, Avisos avisos) {
        this.bd = bd;
        this.avisos = avisos;
    }

    // ---------------------------------------------------------------- vínculos

    /**
     * @param clienteId cliente
     * @return su vínculo vivo (solicitado o activo) con los datos del nutricionista, o null
     */
    public Map<String, Object> vinculoDeCliente(long clienteId) {
        return bd.una("SELECT v.id, v.nutricionista_id, v.estado, v.inicio, u.nombre || ' ' || u.apellidos AS nutricionista, "
                + "n.especialidad FROM vinculos_nutricion v JOIN nutricionistas n ON n.id = v.nutricionista_id "
                + "JOIN usuarios u ON u.id = n.usuario_id WHERE v.cliente_id = ? AND v.estado <> 'finalizado' ORDER BY v.id DESC LIMIT 1",
                clienteId);
    }

    /**
     * El cliente pide un nutricionista (queda "solicitado"). Termina el vínculo anterior,
     * porque solo puede tener uno a la vez.
     * @param clienteId cliente
     * @param nutriId nutricionista
     * @return el vínculo nuevo
     */
    @Transactional
    public Map<String, Object> solicitar(long clienteId, long nutriId) {
        long usuarioNutri = bd.numero("SELECT n.usuario_id FROM nutricionistas n JOIN usuarios u ON u.id = n.usuario_id "
                + "WHERE n.id = ? AND u.estado = 'activo'", nutriId);
        if (usuarioNutri == 0) throw ErrorApi.noExiste("Ese nutricionista no existe o no está activo.");
        bd.ejecutar("UPDATE vinculos_nutricion SET estado = 'finalizado', fin = ? WHERE cliente_id = ? AND estado <> 'finalizado'",
                Fechas.hoy(), clienteId);
        bd.ejecutar("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, creado_en) VALUES (?,?,'solicitado',?,?)",
                clienteId, nutriId, Fechas.hoy(), Fechas.ahora());
        avisos.notificar(usuarioNutri, "Nueva solicitud", avisos.nombreCliente(clienteId) + " quiere empezar un seguimiento contigo.", "info");
        return vinculoDeCliente(clienteId);
    }

    /** @param clienteId cliente que deja a su nutricionista */
    public void terminarVinculo(long clienteId) {
        bd.ejecutar("UPDATE vinculos_nutricion SET estado = 'finalizado', fin = ? WHERE cliente_id = ? AND estado <> 'finalizado'",
                Fechas.hoy(), clienteId);
    }

    /**
     * Clientes de un nutricionista, con su dieta vigente y la fecha de su último diario.
     * @param nutriId nutricionista
     * @param soloActivos true = sin las solicitudes pendientes
     * @return la lista
     */
    public List<Map<String, Object>> clientesDeNutri(long nutriId, boolean soloActivos) {
        return bd.lista("SELECT v.id AS vinculo_id, v.cliente_id, v.estado, v.inicio, u.nombre || ' ' || u.apellidos AS cliente, u.email, "
                + "(SELECT d.nombre FROM asignaciones_dieta a JOIN dietas d ON d.id = a.dieta_id WHERE a.cliente_id = v.cliente_id "
                + "AND a.estado = 'vigente') AS dieta, (SELECT MAX(fecha) FROM diario_comidas dc WHERE dc.cliente_id = v.cliente_id) AS ultimo_diario "
                + "FROM vinculos_nutricion v JOIN clientes cl ON cl.id = v.cliente_id JOIN usuarios u ON u.id = cl.usuario_id "
                + "WHERE v.nutricionista_id = ? AND " + (soloActivos ? "v.estado = 'activo'" : "v.estado <> 'finalizado'")
                + " ORDER BY u.nombre", nutriId);
    }

    /**
     * El nutricionista acepta una solicitud.
     * @param nutriId nutricionista
     * @param vinculoId vínculo
     */
    public void aceptar(long nutriId, long vinculoId) {
        Map<String, Object> v = bd.una("SELECT cliente_id, nutricionista_id, estado FROM vinculos_nutricion WHERE id = ?", vinculoId);
        if (v == null || num(v, "nutricionistaId") != nutriId) throw ErrorApi.noExiste("Esa solicitud no existe.");
        if (!"solicitado".equals(v.get("estado"))) throw ErrorApi.conflicto("Esa solicitud ya no está pendiente.");
        bd.ejecutar("UPDATE vinculos_nutricion SET estado = 'activo', inicio = ? WHERE id = ?", Fechas.hoy(), vinculoId);
        avisos.notificar(avisos.usuarioDeCliente(num(v, "clienteId")), "Solicitud aceptada",
                "Tu nutricionista ha aceptado tu solicitud de seguimiento.", "exito");
    }

    /**
     * Comprueba que el cliente está vinculado (activo) con este nutricionista.
     * @param nutriId nutricionista
     * @param clienteId cliente
     */
    public void comprobarCliente(long nutriId, long clienteId) {
        if (bd.numero("SELECT COUNT(*) FROM vinculos_nutricion WHERE nutricionista_id = ? AND cliente_id = ? AND estado = 'activo'",
                nutriId, clienteId) == 0) {
            throw ErrorApi.prohibido("Ese cliente no está vinculado contigo.");
        }
    }

    // ---------------------------------------------------------------- dietas

    /**
     * @param nutriId 0 = todas (administrador)
     * @param soloActivas sin las archivadas
     * @return las dietas con cuántas comidas tienen
     */
    public List<Map<String, Object>> dietas(long nutriId, boolean soloActivas) {
        return bd.lista("SELECT d.id, d.nutricionista_id, d.nombre, d.objetivo, d.observaciones, d.estado, "
                + "(SELECT COUNT(*) FROM dieta_comidas c WHERE c.dieta_id = d.id) AS comidas FROM dietas d "
                + "WHERE (CAST(? AS BIGINT) = 0 OR d.nutricionista_id = ?) " + (soloActivas ? "AND d.estado = 'activa' " : "")
                + "ORDER BY d.id", nutriId, nutriId);
    }

    /**
     * Dieta con sus comidas.
     * @param id dieta
     * @return la dieta
     */
    public Map<String, Object> dieta(long id) {
        Map<String, Object> d = bd.una("SELECT id, nutricionista_id, nombre, objetivo, observaciones, estado FROM dietas WHERE id = ?", id);
        if (d == null) throw ErrorApi.noExiste("Esa dieta no existe.");
        d.put("comidas", bd.lista("SELECT id, dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones FROM dieta_comidas "
                + "WHERE dieta_id = ? ORDER BY dia_semana, " + ORDEN_MOMENTO, id));
        return d;
    }

    /**
     * Comprueba que la dieta es de este nutricionista.
     * @param nutriId nutricionista
     * @param dietaId dieta
     */
    public void comprobarDieta(long nutriId, long dietaId) {
        long duenio = bd.numero("SELECT nutricionista_id FROM dietas WHERE id = ?", dietaId);
        if (duenio == 0) throw ErrorApi.noExiste("Esa dieta no existe.");
        if (duenio != nutriId) throw ErrorApi.prohibido("Esa dieta es de otro nutricionista.");
    }

    /**
     * Crea (id 0) o modifica una dieta.
     * @param nutriId nutricionista
     * @param id dieta
     * @param p datos
     * @return la dieta guardada
     */
    public Map<String, Object> guardarDieta(long nutriId, long id, Peticiones.Dieta p) {
        String estado = p.estado() == null || p.estado().isBlank() ? "activa" : p.estado();
        if (id == 0) {
            id = bd.insertar("INSERT INTO dietas (nutricionista_id, nombre, objetivo, observaciones, estado, creada_en) "
                    + "VALUES (?,?,?,?,?,?) RETURNING id", nutriId, p.nombre().trim(), n(p.objetivo()), n(p.observaciones()), estado, Fechas.ahora());
        } else {
            comprobarDieta(nutriId, id);
            bd.ejecutar("UPDATE dietas SET nombre = ?, objetivo = ?, observaciones = ?, estado = ? WHERE id = ?",
                    p.nombre().trim(), n(p.objetivo()), n(p.observaciones()), estado, id);
        }
        return dieta(id);
    }

    /**
     * Añade (comidaId 0) o cambia una comida de una dieta.
     * @param nutriId nutricionista
     * @param dietaId dieta
     * @param comidaId comida
     * @param p datos
     * @return la dieta con sus comidas
     */
    public Map<String, Object> guardarComida(long nutriId, long dietaId, long comidaId, Peticiones.Comida p) {
        comprobarDieta(nutriId, dietaId);
        if (comidaId == 0) {
            bd.ejecutar("INSERT INTO dieta_comidas (dieta_id, dia_semana, momento, alimentos, cantidades, indicaciones) VALUES (?,?,?,?,?,?)",
                    dietaId, p.diaSemana(), p.momento(), p.alimentos().trim(), n(p.cantidades()), n(p.indicaciones()));
        } else if (bd.ejecutar("UPDATE dieta_comidas SET dia_semana = ?, momento = ?, alimentos = ?, cantidades = ?, indicaciones = ? "
                + "WHERE id = ? AND dieta_id = ?", p.diaSemana(), p.momento(), p.alimentos().trim(), n(p.cantidades()), n(p.indicaciones()),
                comidaId, dietaId) == 0) {
            throw ErrorApi.noExiste("Esa comida no existe en esta dieta.");
        }
        return dieta(dietaId);
    }

    /**
     * @param nutriId nutricionista
     * @param dietaId dieta
     * @param comidaId comida que se borra
     */
    public void borrarComida(long nutriId, long dietaId, long comidaId) {
        comprobarDieta(nutriId, dietaId);
        if (bd.ejecutar("DELETE FROM dieta_comidas WHERE id = ? AND dieta_id = ?", comidaId, dietaId) == 0) {
            throw ErrorApi.noExiste("Esa comida no existe en esta dieta.");
        }
    }

    /**
     * Asigna una dieta a un cliente: la que tenía pasa a "finalizada" (solo puede haber una vigente).
     * @param nutriId nutricionista
     * @param p cliente y dieta
     */
    @Transactional
    public void asignar(long nutriId, Peticiones.Asignar p) {
        comprobarCliente(nutriId, p.clienteId());
        comprobarDieta(nutriId, p.dietaId());
        bd.ejecutar("UPDATE asignaciones_dieta SET estado = 'finalizada', fecha_fin = ? WHERE cliente_id = ? AND estado = 'vigente'",
                Fechas.hoy(), p.clienteId());
        bd.ejecutar("INSERT INTO asignaciones_dieta (cliente_id, nutricionista_id, dieta_id, fecha_inicio, estado, creada_en) "
                + "VALUES (?,?,?,?,'vigente',?)", p.clienteId(), nutriId, p.dietaId(), Fechas.hoy(), Fechas.ahora());
        avisos.notificar(avisos.usuarioDeCliente(p.clienteId()), "Nueva dieta", "Tu nutricionista te ha asignado un plan nuevo.", "info");
    }

    // ---------------------------------------------------------------- plan del cliente

    /**
     * Dieta vigente del cliente con las comidas de un día, cuáles ha cumplido ese día y el porcentaje total.
     * @param clienteId cliente
     * @param fecha día a mirar (null = hoy)
     * @return el plan, o null si no tiene dieta
     */
    public Map<String, Object> miDieta(long clienteId, LocalDate fecha) {
        LocalDate dia = fecha == null ? Fechas.hoy() : fecha;
        Map<String, Object> d = bd.una("SELECT d.id, d.nutricionista_id, d.nombre, d.objetivo, d.observaciones, d.estado, "
                + "a.id AS asignacion_id, a.fecha_inicio FROM asignaciones_dieta a JOIN dietas d ON d.id = a.dieta_id "
                + "WHERE a.cliente_id = ? AND a.estado = 'vigente'", clienteId);
        if (d == null) return null;
        long asignacion = num(d, "asignacionId");
        d.put("fecha", dia.toString());
        d.put("comidas", bd.lista("SELECT m.id, m.dia_semana, m.momento, m.alimentos, m.cantidades, m.indicaciones, "
                + "COALESCE((SELECT k.cumplida FROM cumplimiento_dieta k WHERE k.asignacion_id = ? AND k.comida_id = m.id AND k.fecha = ?), false) AS cumplida "
                + "FROM dieta_comidas m WHERE m.dieta_id = ? AND m.dia_semana = ? ORDER BY " + ORDEN_MOMENTO,
                asignacion, dia, d.get("id"), dia.getDayOfWeek().getValue()));
        long total = bd.numero("SELECT COUNT(*) FROM dieta_comidas WHERE dieta_id = ?", d.get("id"));
        long hechas = bd.numero("SELECT COUNT(*) FROM cumplimiento_dieta WHERE asignacion_id = ? AND cumplida", asignacion);
        d.put("porcentaje", total == 0 ? 0 : Math.min(100, Math.round(hechas * 100f / total)));
        return d;
    }

    /**
     * Marca o desmarca una comida como hecha (si ya existe la fila se actualiza).
     * @param clienteId cliente
     * @param p comida, fecha y si está cumplida
     * @return el plan de ese día
     */
    public Map<String, Object> marcar(long clienteId, Peticiones.Cumplimiento p) {
        Map<String, Object> a = bd.una("SELECT id, dieta_id FROM asignaciones_dieta WHERE cliente_id = ? AND estado = 'vigente'", clienteId);
        if (a == null) throw ErrorApi.noExiste("No tienes ninguna dieta asignada.");
        if (bd.numero("SELECT COUNT(*) FROM dieta_comidas WHERE id = ? AND dieta_id = ?", p.comidaId(), a.get("dietaId")) == 0) {
            throw ErrorApi.datos("Esa comida no es de tu dieta.");
        }
        if (p.fecha().isAfter(Fechas.hoy())) throw ErrorApi.datos("No puedes marcar comidas de días que aún no han llegado.");
        bd.ejecutar("INSERT INTO cumplimiento_dieta (asignacion_id, comida_id, fecha, cumplida, comentario) VALUES (?,?,?,?,'') "
                + "ON CONFLICT (asignacion_id, comida_id, fecha) DO UPDATE SET cumplida = EXCLUDED.cumplida",
                a.get("id"), p.comidaId(), p.fecha(), p.cumplida());
        return miDieta(clienteId, p.fecha());
    }

    // ---------------------------------------------------------------- diario y seguimiento

    /**
     * @param clienteId cliente
     * @param limite cuántas anotaciones como mucho
     * @return el diario, lo último primero
     */
    public List<Map<String, Object>> diario(long clienteId, int limite) {
        return bd.lista("SELECT id, fecha, momento, alimentos, cantidades, comentario FROM diario_comidas "
                + "WHERE cliente_id = ? ORDER BY fecha DESC, id DESC LIMIT ?", clienteId, limite);
    }

    /**
     * @param clienteId cliente
     * @param p anotación
     * @return el diario actualizado
     */
    public List<Map<String, Object>> guardarDiario(long clienteId, Peticiones.Diario p) {
        if (p.fecha().isAfter(Fechas.hoy())) throw ErrorApi.datos("La fecha no puede ser futura.");
        bd.ejecutar("INSERT INTO diario_comidas (cliente_id, fecha, momento, alimentos, cantidades, comentario, creada_en) VALUES (?,?,?,?,?,?,?)",
                clienteId, p.fecha(), p.momento(), p.alimentos().trim(), n(p.cantidades()), n(p.comentario()), Fechas.ahora());
        return diario(clienteId, 50);
    }

    /**
     * @param clienteId dueño de la anotación
     * @param id anotación que se borra
     */
    public void borrarDiario(long clienteId, long id) {
        if (bd.ejecutar("DELETE FROM diario_comidas WHERE id = ? AND cliente_id = ?", id, clienteId) == 0) {
            throw ErrorApi.noExiste("Esa anotación no existe.");
        }
    }

    /**
     * @param clienteId cliente
     * @param nutriId 0 = de todos sus nutricionistas
     * @return los comentarios, los últimos primero
     */
    public List<Map<String, Object>> seguimientos(long clienteId, long nutriId) {
        return bd.lista("SELECT s.id, s.creado_en AS fecha, s.comentario, u.nombre || ' ' || u.apellidos AS nutricionista "
                + "FROM seguimientos_nutricion s JOIN nutricionistas n ON n.id = s.nutricionista_id JOIN usuarios u ON u.id = n.usuario_id "
                + "WHERE s.cliente_id = ? AND (CAST(? AS BIGINT) = 0 OR s.nutricionista_id = ?) ORDER BY s.creado_en DESC, s.id DESC",
                clienteId, nutriId, nutriId);
    }

    /**
     * Comentario del nutricionista sobre un cliente suyo.
     * @param nutriId nutricionista
     * @param p cliente y comentario
     */
    public void guardarSeguimiento(long nutriId, Peticiones.Seguimiento p) {
        comprobarCliente(nutriId, p.clienteId());
        bd.ejecutar("INSERT INTO seguimientos_nutricion (cliente_id, nutricionista_id, comentario, creado_en) VALUES (?,?,?,?)",
                p.clienteId(), nutriId, p.comentario().trim(), Fechas.ahora());
        avisos.notificar(avisos.usuarioDeCliente(p.clienteId()), "Nuevo comentario",
                "Tu nutricionista ha añadido un comentario de seguimiento.", "info");
    }

    /**
     * Ficha completa de un cliente para su nutricionista (pantalla Seguimiento).
     * @param nutriId nutricionista
     * @param clienteId cliente
     * @return dieta, diario y comentarios
     */
    public Map<String, Object> fichaCliente(long nutriId, long clienteId) {
        comprobarCliente(nutriId, clienteId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("cliente", avisos.nombreCliente(clienteId));
        m.put("dieta", miDieta(clienteId, null));
        m.put("diario", diario(clienteId, 30));
        m.put("seguimientos", seguimientos(clienteId, nutriId));
        return m;
    }

    // ---------------------------------------------------------------- administrador

    /**
     * El administrador vincula directamente (queda activo). Termina el vínculo anterior.
     * @param clienteId cliente
     * @param nutriId nutricionista
     */
    @Transactional
    public void vincularDirecto(long clienteId, long nutriId) {
        if (avisos.usuarioDeCliente(clienteId) == 0) throw ErrorApi.noExiste("Ese cliente no existe.");
        if (bd.numero("SELECT COUNT(*) FROM nutricionistas WHERE id = ?", nutriId) == 0) throw ErrorApi.noExiste("Ese nutricionista no existe.");
        bd.ejecutar("UPDATE vinculos_nutricion SET estado = 'finalizado', fin = ? WHERE cliente_id = ? AND estado <> 'finalizado'",
                Fechas.hoy(), clienteId);
        bd.ejecutar("INSERT INTO vinculos_nutricion (cliente_id, nutricionista_id, estado, inicio, creado_en) VALUES (?,?,'activo',?,?)",
                clienteId, nutriId, Fechas.hoy(), Fechas.ahora());
    }

    /**
     * El administrador asigna un plan: el cliente queda vinculado al autor del plan (AdminNutriActivity).
     * @param p cliente y dieta
     */
    @Transactional
    public void asignarComoAdmin(Peticiones.Asignar p) {
        long autor = bd.numero("SELECT nutricionista_id FROM dietas WHERE id = ?", p.dietaId());
        if (autor == 0) throw ErrorApi.noExiste("Esa dieta no existe.");
        if (bd.numero("SELECT COUNT(*) FROM vinculos_nutricion WHERE cliente_id = ? AND nutricionista_id = ? AND estado = 'activo'",
                p.clienteId(), autor) == 0) {
            vincularDirecto(p.clienteId(), autor);
        }
        asignar(autor, p);
    }
}
