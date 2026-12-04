package com.losrizos.api.servicio;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;
import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.error.ErrorApi;
import com.losrizos.api.seguridad.Jwt;
import com.losrizos.api.seguridad.Yo;

/**
 * Login, cierre de sesión, contraseñas y registro de nutricionistas.
 * <p>Las contraseñas se guardan con BCrypt. BCrypt mete una "sal" distinta en cada contraseña
 * y es lento a propósito, así que aunque alguien robe la base de datos le cuesta mucho
 * sacar las contraseñas.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class AuthServicio {

    private static final Logger LOG = LoggerFactory.getLogger(AuthServicio.class);

    /** Mismo cifrador para toda la API. */
    public static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder();

    /** Consulta del usuario con su rol (el de user_roles manda, como en la app). */
    static final String SELECT_USUARIO = "SELECT u.id, u.email, COALESCE((SELECT role FROM user_roles r WHERE r.user_id = u.id "
            + "ORDER BY r.id DESC LIMIT 1), u.rol) AS rol, u.nombre, u.apellidos, u.telefono, u.estado FROM usuarios u ";

    private final Bd bd;
    private final Jwt jwt;
    private final ObjectProvider<JavaMailSender> correo;
    private final boolean correoSimulado;
    private final String remitente;
    private final SecureRandom azar = new SecureRandom();

    /**
     * @param bd base de datos
     * @param jwt tokens
     * @param correo envío de correos (si está configurado)
     * @param correoSimulado true para no mandar correos de verdad
     * @param remitente cuenta desde la que se envía
     */
    public AuthServicio(Bd bd, Jwt jwt, ObjectProvider<JavaMailSender> correo,
            @Value("${losrizos.correo-simulado:true}") boolean correoSimulado, @Value("${spring.mail.username:}") String remitente) {
        this.bd = bd;
        this.jwt = jwt;
        this.correo = correo;
        this.correoSimulado = correoSimulado || remitente.isBlank();
        this.remitente = remitente;
    }

    /**
     * Comprueba correo y contraseña y crea una sesión.
     * @param p correo y contraseña
     * @return token, segundos que dura y datos del usuario
     */
    @Transactional
    public Map<String, Object> login(Peticiones.Login p) {
        Map<String, Object> fila = bd.una("SELECT id, password, estado FROM usuarios WHERE lower(email) = lower(?)", p.email().trim());
        // Mismo mensaje si no existe el correo o si falla la contraseña: así no se puede averiguar qué correos hay
        if (fila == null || !BCRYPT.matches(p.password(), (String) fila.get("password"))) {
            throw ErrorApi.sinSesion("Correo o contraseña incorrectos.");
        }
        if (!"activo".equals(fila.get("estado"))) throw ErrorApi.prohibido("Tu cuenta está desactivada. Habla con recepción.");
        long id = ((Number) fila.get("id")).longValue();
        Map<String, Object> usuario = usuario(id);

        String jti = Jwt.nuevoJti();
        bd.ejecutar("INSERT INTO sesiones (token, usuario_id, creada_en, caduca_en) VALUES (?,?,?,?)",
                jti, id, Fechas.ahora(), Fechas.ahora().plusSeconds(jwt.segundos()));
        bd.ejecutar("DELETE FROM sesiones WHERE caduca_en < now()"); // limpieza de sesiones viejas

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("token", jwt.crear(jti, id, (String) usuario.get("rol")));
        r.put("caducaEn", jwt.segundos());
        r.put("usuario", usuario);
        return r;
    }

    /** @param yo usuario cuya sesión se cierra */
    public void logout(Yo yo) {
        bd.ejecutar("DELETE FROM sesiones WHERE token = ?", yo.jti());
    }

    /**
     * Datos del usuario y de su ficha (cliente, monitor o nutricionista), como Consultas.buscarUsuario.
     * @param usuarioId id del usuario
     * @return los datos sin la contraseña
     */
    public Map<String, Object> usuario(long usuarioId) {
        Map<String, Object> u = bd.una(SELECT_USUARIO + "WHERE u.id = ?", usuarioId);
        if (u == null) throw ErrorApi.noExiste("Ese usuario no existe.");
        Map<String, Object> perfil = switch ((String) u.get("rol")) {
            case "cliente" -> bd.una("SELECT id AS id_perfil, fecha_nacimiento, fecha_alta FROM clientes WHERE usuario_id = ?", usuarioId);
            case "monitor" -> bd.una("SELECT id AS id_perfil, especialidad, descripcion, horario FROM monitores WHERE usuario_id = ?", usuarioId);
            case "nutricionista" -> bd.una("SELECT id AS id_perfil, numero_colegiado AS colegiado, especialidad, presentacion "
                    + "FROM nutricionistas WHERE usuario_id = ?", usuarioId);
            default -> Map.of("idPerfil", 0L);
        };
        if (perfil != null) u.putAll(perfil);
        return u;
    }

    /**
     * Cambio de contraseña desde el perfil.
     * @param yo usuario
     * @param p contraseña actual y nueva
     */
    public void cambiarPassword(Yo yo, Peticiones.CambioPassword p) {
        String guardada = bd.texto("SELECT password FROM usuarios WHERE id = ?", yo.usuarioId());
        if (!BCRYPT.matches(p.actual(), guardada)) throw ErrorApi.datos("La contraseña actual no es correcta.");
        bd.ejecutar("UPDATE usuarios SET password = ? WHERE id = ?", BCRYPT.encode(p.nueva()), yo.usuarioId());
        // Se cierran las demás sesiones (por si alguien tenía la contraseña antigua)
        bd.ejecutar("DELETE FROM sesiones WHERE usuario_id = ? AND token <> ?", yo.usuarioId(), yo.jti());
    }

    /**
     * Crea un código de 6 cifras que caduca en 30 minutos y lo manda por correo.
     * Si el correo no existe no se dice nada (para no dar pistas de qué cuentas hay).
     * @param email correo de la cuenta
     */
    public void recuperar(String email) {
        Map<String, Object> u = bd.una("SELECT id, nombre, email FROM usuarios WHERE lower(email) = lower(?) AND estado = 'activo'", email.trim());
        if (u == null) return;
        String codigo;
        do {
            codigo = String.valueOf(100000 + azar.nextInt(900000));
        } while (bd.numero("SELECT COUNT(*) FROM recuperaciones WHERE token = ?", codigo) > 0);
        bd.ejecutar("INSERT INTO recuperaciones (usuario_id, token, caduca_en, usada, creada_en) VALUES (?,?,?,false,?)",
                u.get("id"), codigo, Fechas.ahora().plusMinutes(30), Fechas.ahora());
        enviarCodigo((String) u.get("email"), (String) u.get("nombre"), codigo);
    }

    private void enviarCodigo(String para, String nombre, String codigo) {
        if (correoSimulado) {
            LOG.info("[Correo simulado] Código de recuperación para {}: {}", para, codigo);
            return;
        }
        JavaMailSender envio = correo.getIfAvailable();
        if (envio == null) {
            LOG.warn("No hay servidor de correo configurado; no se ha podido enviar el código a {}", para);
            return;
        }
        SimpleMailMessage m = new SimpleMailMessage();
        m.setFrom(remitente);
        m.setTo(para);
        m.setSubject("Los Rizos Fit Hub - Recuperar contraseña");
        m.setText("Hola " + nombre + ",\n\nTu código para cambiar la contraseña es: " + codigo
                + "\n\nCaduca en 30 minutos. Si no lo has pedido tú, ignora este correo.\n\nLos Rizos Fit Hub");
        try {
            envio.send(m);
        } catch (Exception e) {
            LOG.error("No se ha podido enviar el correo de recuperación: {}", e.getMessage());
            throw new ErrorApi(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "No se ha podido enviar el correo. Prueba más tarde.");
        }
    }

    /**
     * Pone la contraseña nueva si el código vale.
     * @param p código y contraseña
     */
    @Transactional
    public void restablecer(Peticiones.Restablecer p) {
        Map<String, Object> r = bd.una("SELECT id, usuario_id, usada, caduca_en FROM recuperaciones WHERE token = ? FOR UPDATE", p.codigo().trim());
        if (r == null) throw ErrorApi.datos("El código no es correcto.");
        if (Boolean.TRUE.equals(r.get("usada"))) throw ErrorApi.datos("Ese código ya se ha usado. Pide otro.");
        if (bd.numero("SELECT COUNT(*) FROM recuperaciones WHERE id = ? AND caduca_en < ?", r.get("id"), Fechas.ahora()) > 0) {
            throw ErrorApi.datos("El código ha caducado. Pide otro.");
        }
        bd.ejecutar("UPDATE usuarios SET password = ? WHERE id = ?", BCRYPT.encode(p.password()), r.get("usuario_id"));
        bd.ejecutar("UPDATE recuperaciones SET usada = true WHERE id = ?", r.get("id"));
        bd.ejecutar("DELETE FROM sesiones WHERE usuario_id = ?", r.get("usuario_id"));
    }

    /**
     * Registro público de un nutricionista (pantalla de registro de la app).
     * @param p datos del formulario
     * @return el usuario creado
     */
    @Transactional
    public Map<String, Object> registrarNutricionista(Peticiones.RegistroNutri p) {
        comprobarEmail(p.email(), 0);
        if (bd.numero("SELECT COUNT(*) FROM nutricionistas WHERE lower(numero_colegiado) = lower(?)", p.colegiado().trim()) > 0) {
            throw ErrorApi.conflicto("Ese número de colegiado ya está registrado.");
        }
        long id = bd.insertar("INSERT INTO usuarios (email, password, rol, nombre, apellidos, telefono, estado) "
                        + "VALUES (?,?,'nutricionista',?,?,?,'activo') RETURNING id",
                p.email().trim().toLowerCase(Locale.ROOT), BCRYPT.encode(p.password()), p.nombre().trim(), p.apellidos().trim(),
                n(p.telefono()));
        bd.ejecutar("INSERT INTO user_roles (user_id, role) VALUES (?, 'nutricionista')", id);
        bd.ejecutar("INSERT INTO nutricionistas (usuario_id, numero_colegiado, especialidad, presentacion, creado_en) VALUES (?,?,?,?,?)",
                id, p.colegiado().trim().toUpperCase(Locale.ROOT), p.especialidad().trim(), n(p.presentacion()), Fechas.ahora());
        return usuario(id);
    }

    /**
     * Da error 409 si otro usuario ya tiene ese correo.
     * @param email correo
     * @param menosUsuarioId usuario que se está editando (0 si es nuevo)
     */
    public void comprobarEmail(String email, long menosUsuarioId) {
        if (bd.numero("SELECT COUNT(*) FROM usuarios WHERE lower(email) = lower(?) AND id <> ?", email.trim(), menosUsuarioId) > 0) {
            throw ErrorApi.conflicto("Ya hay un usuario con ese correo.");
        }
    }

    /**
     * @param s texto que puede venir null
     * @return el texto sin espacios a los lados, o "" si es null
     */
    static String n(String s) {
        return s == null ? "" : s.trim();
    }
}
