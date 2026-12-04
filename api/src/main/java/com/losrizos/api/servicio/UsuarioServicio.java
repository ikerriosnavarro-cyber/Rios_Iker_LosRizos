package com.losrizos.api.servicio;

import static com.losrizos.api.servicio.AuthServicio.BCRYPT;
import static com.losrizos.api.servicio.AuthServicio.SELECT_USUARIO;
import static com.losrizos.api.servicio.AuthServicio.n;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;
import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.error.ErrorApi;
import com.losrizos.api.seguridad.Yo;

/**
 * Clientes, monitores y nutricionistas (pantallas de usuarios del administrador) y el perfil propio.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class UsuarioServicio {

    private final Bd bd;
    private final AuthServicio auth;

    /**
     * @param bd base de datos
     * @param auth para leer usuarios y comprobar correos
     */
    public UsuarioServicio(Bd bd, AuthServicio auth) {
        this.bd = bd;
        this.auth = auth;
    }

    private static String busqueda(String b) {
        return "%" + (b == null ? "" : b.trim().toLowerCase(Locale.ROOT)) + "%";
    }

    // ---------------------------------------------------------------- clientes

    /**
     * @param texto búsqueda por nombre, correo o teléfono
     * @param estado "" (todos), activo o inactivo
     * @return los clientes
     */
    public List<Map<String, Object>> clientes(String texto, String estado) {
        String e = estado == null ? "" : estado;
        return bd.lista(SELECT_USUARIO.replace("FROM usuarios u", ", cl.id AS id_perfil, cl.fecha_nacimiento, cl.fecha_alta "
                        + "FROM usuarios u JOIN clientes cl ON cl.usuario_id = u.id")
                        + "WHERE (? = '' OR u.estado = ?) AND lower(u.nombre || ' ' || u.apellidos || ' ' || u.email || ' ' || u.telefono) LIKE ? "
                        + "ORDER BY cl.id", e, e, busqueda(texto));
    }

    /**
     * @param clienteId id en clientes
     * @return los datos del cliente
     */
    public Map<String, Object> cliente(long clienteId) {
        long usuarioId = bd.numero("SELECT usuario_id FROM clientes WHERE id = ?", clienteId);
        if (usuarioId == 0) throw ErrorApi.noExiste("Ese cliente no existe.");
        return auth.usuario(usuarioId);
    }

    // ---------------------------------------------------------------- monitores

    /**
     * @param texto búsqueda por nombre, correo o especialidad
     * @return los monitores
     */
    public List<Map<String, Object>> monitores(String texto) {
        return bd.lista(SELECT_USUARIO.replace("FROM usuarios u", ", m.id AS id_perfil, m.especialidad, m.descripcion, m.horario "
                        + "FROM usuarios u JOIN monitores m ON m.usuario_id = u.id")
                        + "WHERE lower(u.nombre || ' ' || u.apellidos || ' ' || u.email || ' ' || m.especialidad) LIKE ? ORDER BY m.id",
                busqueda(texto));
    }

    /**
     * @param monitorId id en monitores
     * @return los datos del monitor
     */
    public Map<String, Object> monitor(long monitorId) {
        long usuarioId = bd.numero("SELECT usuario_id FROM monitores WHERE id = ?", monitorId);
        if (usuarioId == 0) throw ErrorApi.noExiste("Ese monitor no existe.");
        return auth.usuario(usuarioId);
    }

    // ---------------------------------------------------------------- crear y editar

    /**
     * Crea o modifica un cliente o un monitor (Consultas.guardarUsuario).
     * @param rol cliente o monitor
     * @param perfilId id en clientes/monitores (0 = nuevo)
     * @param p datos del formulario
     * @return el usuario guardado
     */
    @Transactional
    public Map<String, Object> guardar(String rol, long perfilId, Peticiones.Usuario p) {
        boolean cliente = "cliente".equals(rol);
        String tabla = cliente ? "clientes" : "monitores";
        long usuarioId = 0;
        if (perfilId != 0) {
            usuarioId = bd.numero("SELECT usuario_id FROM " + tabla + " WHERE id = ?", perfilId);
            if (usuarioId == 0) throw ErrorApi.noExiste("Ese " + rol + " no existe.");
        }
        auth.comprobarEmail(p.email(), usuarioId);
        String estado = p.estado() == null || p.estado().isBlank() ? "activo" : p.estado();
        String email = p.email().trim().toLowerCase(Locale.ROOT);

        if (usuarioId == 0) {
            if (p.password() == null || p.password().isBlank()) throw ErrorApi.datos("La contraseña es obligatoria al crear un usuario.");
            usuarioId = bd.insertar("INSERT INTO usuarios (email, password, rol, nombre, apellidos, telefono, estado) "
                    + "VALUES (?,?,?,?,?,?,?) RETURNING id", email, BCRYPT.encode(p.password()), rol, p.nombre().trim(),
                    p.apellidos().trim(), n(p.telefono()), estado);
            bd.ejecutar("INSERT INTO user_roles (user_id, role) VALUES (?, ?)", usuarioId, rol);
            if (cliente) {
                bd.ejecutar("INSERT INTO clientes (usuario_id, fecha_nacimiento, fecha_alta) VALUES (?,?,?)", usuarioId,
                        p.fechaNacimiento(), p.fechaAlta() == null ? Fechas.hoy() : p.fechaAlta());
            } else {
                bd.ejecutar("INSERT INTO monitores (usuario_id, especialidad, descripcion, horario) VALUES (?,?,?,?)",
                        usuarioId, n(p.especialidad()), n(p.descripcion()), n(p.horario()));
            }
        } else {
            bd.ejecutar("UPDATE usuarios SET email = ?, nombre = ?, apellidos = ?, telefono = ?, estado = ? WHERE id = ?",
                    email, p.nombre().trim(), p.apellidos().trim(), n(p.telefono()), estado, usuarioId);
            if (p.password() != null && !p.password().isBlank()) {
                bd.ejecutar("UPDATE usuarios SET password = ? WHERE id = ?", BCRYPT.encode(p.password()), usuarioId);
            }
            if (cliente) {
                bd.ejecutar("UPDATE clientes SET fecha_nacimiento = ?, fecha_alta = COALESCE(?, fecha_alta) WHERE id = ?",
                        p.fechaNacimiento(), p.fechaAlta(), perfilId);
            } else {
                bd.ejecutar("UPDATE monitores SET especialidad = ?, descripcion = ?, horario = ? WHERE id = ?",
                        n(p.especialidad()), n(p.descripcion()), n(p.horario()), perfilId);
            }
            if ("inactivo".equals(estado)) bd.ejecutar("DELETE FROM sesiones WHERE usuario_id = ?", usuarioId);
        }
        return auth.usuario(usuarioId);
    }

    /**
     * Activa o desactiva una cuenta (al desactivarla se le cierran las sesiones).
     * @param tabla clientes, monitores o nutricionistas
     * @param perfilId id en esa tabla
     * @param estado activo o inactivo
     */
    @Transactional
    public void cambiarEstado(String tabla, long perfilId, String estado) {
        if (!"activo".equals(estado) && !"inactivo".equals(estado)) throw ErrorApi.datos("El estado tiene que ser activo o inactivo.");
        long usuarioId = bd.numero("SELECT usuario_id FROM " + tabla + " WHERE id = ?", perfilId);
        if (usuarioId == 0) throw ErrorApi.noExiste("Ese usuario no existe.");
        bd.ejecutar("UPDATE usuarios SET estado = ? WHERE id = ?", estado, usuarioId);
        if ("inactivo".equals(estado)) bd.ejecutar("DELETE FROM sesiones WHERE usuario_id = ?", usuarioId);
    }

    /**
     * Borra la cuenta; ON DELETE CASCADE borra su ficha, reservas, clases (monitor), etc.
     * @param tabla clientes, monitores o nutricionistas
     * @param perfilId id en esa tabla
     */
    public void borrar(String tabla, long perfilId) {
        long usuarioId = bd.numero("SELECT usuario_id FROM " + tabla + " WHERE id = ?", perfilId);
        if (usuarioId == 0) throw ErrorApi.noExiste("Ese usuario no existe.");
        bd.ejecutar("DELETE FROM usuarios WHERE id = ?", usuarioId);
    }

    /**
     * @param clienteId cliente
     * @return reservas que no están canceladas (se avisa antes de borrar)
     */
    public long reservasActivas(long clienteId) {
        return bd.numero("SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND estado <> 'cancelada'", clienteId);
    }

    // ---------------------------------------------------------------- nutricionistas

    /**
     * @param soloActivos true = lo que ve el cliente
     * @return los nutricionistas con cuántos clientes activos tienen
     */
    public List<Map<String, Object>> nutricionistas(boolean soloActivos) {
        return bd.lista(SELECT_USUARIO.replace("FROM usuarios u", ", n.id AS id_perfil, n.numero_colegiado AS colegiado, n.especialidad, "
                + "n.presentacion, (SELECT COUNT(*) FROM vinculos_nutricion v WHERE v.nutricionista_id = n.id AND v.estado = 'activo') AS clientes "
                + "FROM usuarios u JOIN nutricionistas n ON n.usuario_id = u.id")
                + (soloActivos ? "WHERE u.estado = 'activo' " : "") + "ORDER BY n.id");
    }

    /**
     * @param nutriId id en nutricionistas
     * @return sus datos
     */
    public Map<String, Object> nutricionista(long nutriId) {
        long usuarioId = bd.numero("SELECT usuario_id FROM nutricionistas WHERE id = ?", nutriId);
        if (usuarioId == 0) throw ErrorApi.noExiste("Ese nutricionista no existe.");
        return auth.usuario(usuarioId);
    }

    // ---------------------------------------------------------------- perfil propio

    /**
     * Guarda el perfil del usuario que ha entrado (pantalla Perfil).
     * @param yo usuario
     * @param p datos
     * @return el perfil actualizado
     */
    @Transactional
    public Map<String, Object> guardarPerfil(Yo yo, Peticiones.Perfil p) {
        auth.comprobarEmail(p.email(), yo.usuarioId());
        bd.ejecutar("UPDATE usuarios SET nombre = ?, apellidos = ?, email = ?, telefono = ? WHERE id = ?",
                p.nombre().trim(), p.apellidos().trim(), p.email().trim().toLowerCase(Locale.ROOT), n(p.telefono()), yo.usuarioId());
        if (yo.esCliente()) {
            bd.ejecutar("UPDATE clientes SET fecha_nacimiento = ? WHERE id = ?", p.fechaNacimiento(), yo.perfilId());
        } else if (yo.esMonitor()) {
            bd.ejecutar("UPDATE monitores SET especialidad = ?, horario = ?, descripcion = ? WHERE id = ?",
                    n(p.especialidad()), n(p.horario()), n(p.descripcion()), yo.perfilId());
        } else if (yo.esNutri()) {
            if (p.colegiado() == null || p.colegiado().isBlank()) throw ErrorApi.datos("El número de colegiado es obligatorio.");
            if (bd.numero("SELECT COUNT(*) FROM nutricionistas WHERE lower(numero_colegiado) = lower(?) AND id <> ?",
                    p.colegiado().trim(), yo.perfilId()) > 0) {
                throw ErrorApi.conflicto("Ese número de colegiado ya está registrado.");
            }
            bd.ejecutar("UPDATE nutricionistas SET numero_colegiado = ?, especialidad = ?, presentacion = ? WHERE id = ?",
                    p.colegiado().trim().toUpperCase(Locale.ROOT), n(p.especialidad()), n(p.presentacion()), yo.perfilId());
        }
        return auth.usuario(yo.usuarioId());
    }
}
