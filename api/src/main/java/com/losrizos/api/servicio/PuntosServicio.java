package com.losrizos.api.servicio;

import static com.losrizos.api.servicio.AuthServicio.n;

import java.security.SecureRandom;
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
 * Puntos, premios y canjes.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class PuntosServicio {

    private static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Bd bd;
    private final SecureRandom azar = new SecureRandom();

    /** @param bd base de datos */
    public PuntosServicio(Bd bd) {
        this.bd = bd;
    }

    /**
     * 100 puntos por cada hora de clase reservada y ya terminada (función otorgar_puntos de la web).
     * Como reserva_id es UNIQUE en movimientos_puntos, una reserva nunca da puntos dos veces.
     */
    public void otorgarPuntos() {
        bd.ejecutar("INSERT INTO movimientos_puntos (cliente_id, reserva_id, puntos, motivo, fecha) "
                + "SELECT r.cliente_id, r.id, GREATEST(1, ROUND(a.duracion * 100.0 / 60)), a.nombre, c.fecha "
                + "FROM reservas r JOIN clases c ON c.id = r.clase_id JOIN actividades a ON a.id = c.actividad_id "
                + "WHERE r.estado IN ('confirmada','asistio') AND (c.fecha + c.hora_fin) < ? "
                + "AND NOT EXISTS (SELECT 1 FROM movimientos_puntos m WHERE m.reserva_id = r.id) "
                + "ON CONFLICT (reserva_id) DO NOTHING", Fechas.ahora());
    }

    /**
     * Saldo y movimientos de un cliente (pantalla Puntos).
     * @param clienteId cliente
     * @return saldo y lista de movimientos
     */
    @Transactional
    public Map<String, Object> puntos(long clienteId) {
        otorgarPuntos();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("saldo", saldo(clienteId));
        m.put("movimientos", bd.lista("SELECT id, motivo, fecha, puntos, canje_id IS NOT NULL AS es_canje FROM movimientos_puntos "
                + "WHERE cliente_id = ? ORDER BY fecha DESC, id DESC", clienteId));
        return m;
    }

    /**
     * @param clienteId cliente
     * @return la suma de sus movimientos
     */
    public long saldo(long clienteId) {
        return bd.numero("SELECT COALESCE(SUM(puntos), 0) FROM movimientos_puntos WHERE cliente_id = ?", clienteId);
    }

    /**
     * @param soloActivas true = las que se pueden canjear
     * @return el catálogo ordenado por puntos
     */
    public List<Map<String, Object>> recompensas(boolean soloActivas) {
        return bd.lista("SELECT id, nombre, descripcion, puntos, activa FROM recompensas "
                + (soloActivas ? "WHERE activa " : "") + "ORDER BY puntos, id");
    }

    /**
     * @param id premio
     * @return el premio
     */
    public Map<String, Object> recompensa(long id) {
        Map<String, Object> r = bd.una("SELECT id, nombre, descripcion, puntos, activa FROM recompensas WHERE id = ?", id);
        if (r == null) throw ErrorApi.noExiste("Ese premio no existe.");
        return r;
    }

    /**
     * Crea (id 0) o modifica un premio.
     * @param id premio
     * @param p datos
     * @return el premio guardado
     */
    public Map<String, Object> guardarRecompensa(long id, Peticiones.Recompensa p) {
        boolean activa = p.activa() == null || p.activa();
        if (id == 0) {
            id = bd.insertar("INSERT INTO recompensas (nombre, descripcion, puntos, activa, creada_en) VALUES (?,?,?,?,?) RETURNING id",
                    p.nombre().trim(), n(p.descripcion()), p.puntos(), activa, Fechas.ahora());
        } else {
            recompensa(id);
            bd.ejecutar("UPDATE recompensas SET nombre = ?, descripcion = ?, puntos = ?, activa = ? WHERE id = ?",
                    p.nombre().trim(), n(p.descripcion()), p.puntos(), activa, id);
        }
        return recompensa(id);
    }

    /** @param id premio que se borra */
    public void borrarRecompensa(long id) {
        if (bd.ejecutar("DELETE FROM recompensas WHERE id = ?", id) == 0) throw ErrorApi.noExiste("Ese premio no existe.");
    }

    /**
     * Canjea un premio: comprueba el saldo, crea el canje con un código LR-XXXX y descuenta los puntos.
     * Todo en una transacción y bloqueando al cliente, para que dos canjes a la vez no dejen el saldo en negativo.
     * @param clienteId cliente
     * @param recompensaId premio
     * @return el canje creado (con el código) y el saldo que queda
     */
    @Transactional
    public Map<String, Object> canjear(long clienteId, long recompensaId) {
        Map<String, Object> r = recompensa(recompensaId);
        if (!Boolean.TRUE.equals(r.get("activa"))) throw ErrorApi.datos("Ese premio ya no se puede canjear.");
        bd.numero("SELECT id FROM clientes WHERE id = ? FOR UPDATE", clienteId);
        otorgarPuntos();
        int coste = ((Number) r.get("puntos")).intValue();
        if (saldo(clienteId) < coste) throw ErrorApi.conflicto("No tienes puntos suficientes para este premio.");
        String codigo;
        do {
            StringBuilder sb = new StringBuilder("LR-");
            for (int i = 0; i < 4; i++) sb.append(LETRAS.charAt(azar.nextInt(LETRAS.length())));
            codigo = sb.toString();
        } while (bd.numero("SELECT COUNT(*) FROM canjes WHERE codigo = ?", codigo) > 0);
        long canjeId = bd.insertar("INSERT INTO canjes (cliente_id, recompensa_id, puntos, codigo, estado, creado_en) "
                + "VALUES (?,?,?,?,'pendiente',?) RETURNING id", clienteId, recompensaId, coste, codigo, Fechas.ahora());
        bd.ejecutar("INSERT INTO movimientos_puntos (cliente_id, canje_id, puntos, motivo, fecha) VALUES (?,?,?,?,?)",
                clienteId, canjeId, -coste, r.get("nombre"), Fechas.hoy());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", canjeId);
        m.put("codigo", codigo);
        m.put("premio", r.get("nombre"));
        m.put("puntos", coste);
        m.put("saldo", saldo(clienteId));
        return m;
    }

    /**
     * @param clienteId 0 = todos (administrador)
     * @param codigo búsqueda por código
     * @return los canjes, los últimos primero
     */
    public List<Map<String, Object>> canjes(long clienteId, String codigo) {
        return bd.lista("SELECT k.id, k.codigo, r.nombre AS premio, u.nombre || ' ' || u.apellidos AS cliente, k.cliente_id, k.puntos, "
                        + "k.creado_en AS fecha, k.estado FROM canjes k JOIN recompensas r ON r.id = k.recompensa_id "
                        + "JOIN clientes cl ON cl.id = k.cliente_id JOIN usuarios u ON u.id = cl.usuario_id "
                        + "WHERE (CAST(? AS BIGINT) = 0 OR k.cliente_id = ?) AND lower(k.codigo) LIKE ? ORDER BY k.id DESC",
                clienteId, clienteId, "%" + (codigo == null ? "" : codigo.trim().toLowerCase(Locale.ROOT)) + "%");
    }

    /** @param canjeId canje que se marca como entregado */
    public void marcarEntregado(long canjeId) {
        if (bd.ejecutar("UPDATE canjes SET estado = 'entregado' WHERE id = ?", canjeId) == 0) throw ErrorApi.noExiste("Ese canje no existe.");
    }
}
