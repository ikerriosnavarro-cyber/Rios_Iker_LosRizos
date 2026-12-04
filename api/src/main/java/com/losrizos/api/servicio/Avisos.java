package com.losrizos.api.servicio;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;

/**
 * Notificaciones de la campana (tabla notificaciones).
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class Avisos {

    private final Bd bd;

    /** @param bd acceso a la base de datos */
    public Avisos(Bd bd) {
        this.bd = bd;
    }

    /**
     * Crea una notificación.
     * @param usuarioId para quién (0 = nadie, no hace nada)
     * @param titulo título
     * @param mensaje texto
     * @param tipo exito, info, aviso o error
     */
    public void notificar(long usuarioId, String titulo, String mensaje, String tipo) {
        if (usuarioId == 0) return;
        bd.ejecutar("INSERT INTO notificaciones (usuario_id, titulo, mensaje, tipo, leida, creada_en) VALUES (?,?,?,?,false,?)",
                usuarioId, titulo, mensaje, tipo, Fechas.ahora());
    }

    /**
     * @param usuarioId usuario
     * @param limite cuántas como mucho
     * @return sus notificaciones, las nuevas primero
     */
    public List<Map<String, Object>> lista(long usuarioId, int limite) {
        return bd.lista("SELECT id, titulo, mensaje, tipo, leida, creada_en FROM notificaciones WHERE usuario_id = ? "
                + "ORDER BY creada_en DESC, id DESC LIMIT ?", usuarioId, limite);
    }

    /**
     * @param usuarioId usuario
     * @return cuántas tiene sin leer
     */
    public long noLeidas(long usuarioId) {
        return bd.numero("SELECT COUNT(*) FROM notificaciones WHERE usuario_id = ? AND NOT leida", usuarioId);
    }

    /** @param usuarioId usuario al que se le marcan todas como leídas */
    public void marcarLeidas(long usuarioId) {
        bd.ejecutar("UPDATE notificaciones SET leida = true WHERE usuario_id = ?", usuarioId);
    }

    /**
     * @param clienteId id en clientes
     * @return su id de usuario
     */
    public long usuarioDeCliente(long clienteId) {
        return bd.numero("SELECT usuario_id FROM clientes WHERE id = ?", clienteId);
    }

    /**
     * @param clienteId id en clientes
     * @return "Nombre Apellidos"
     */
    public String nombreCliente(long clienteId) {
        return bd.texto("SELECT u.nombre || ' ' || u.apellidos FROM clientes c JOIN usuarios u ON u.id = c.usuario_id WHERE c.id = ?", clienteId);
    }
}
