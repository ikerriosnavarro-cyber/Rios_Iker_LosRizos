package com.losrizos.api.seguridad;

import java.util.Arrays;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.error.ErrorApi;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Se ejecuta antes de cada petición a /api (menos login, registro y recuperar contraseña).
 * <ol>
 *   <li>Lee la cabecera {@code Authorization: Bearer <token>}.</li>
 *   <li>Comprueba la firma y la caducidad del JWT.</li>
 *   <li>Mira que la sesión siga en la tabla sesiones (si cerró sesión, ya no vale)
 *       y que el usuario siga activo.</li>
 *   <li>Si el método tiene {@link Roles}, comprueba que su rol esté permitido.</li>
 * </ol>
 * Si todo va bien deja un {@link Yo} en la petición para el controlador.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Component
public class FiltroToken implements HandlerInterceptor {

    private final Jwt jwt;
    private final Bd bd;

    /**
     * @param jwt para leer los tokens
     * @param bd para mirar la sesión y el usuario
     */
    public FiltroToken(Jwt jwt, Bd bd) {
        this.jwt = jwt;
        this.bd = bd;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true; // preguntas de CORS del navegador
        if (!(handler instanceof HandlerMethod metodo)) return true;

        String cabecera = req.getHeader("Authorization");
        if (cabecera == null || !cabecera.startsWith("Bearer ")) {
            throw ErrorApi.sinSesion("Falta el token. Inicia sesión primero.");
        }
        Claims datos = jwt.leer(cabecera.substring(7).trim());
        if (datos == null) throw ErrorApi.sinSesion("La sesión no es válida o ha caducado. Vuelve a entrar.");

        long usuarioId = Long.parseLong(datos.getSubject());
        Map<String, Object> u = bd.una("SELECT u.estado, COALESCE((SELECT role FROM user_roles r WHERE r.user_id = u.id "
                        + "ORDER BY r.id DESC LIMIT 1), u.rol) AS rol FROM usuarios u "
                        + "JOIN sesiones s ON s.usuario_id = u.id WHERE u.id = ? AND s.token = ? AND s.caduca_en > now()",
                usuarioId, datos.getId());
        if (u == null) throw ErrorApi.sinSesion("La sesión se ha cerrado. Vuelve a entrar.");
        if (!"activo".equals(u.get("estado"))) throw ErrorApi.prohibido("Tu cuenta está desactivada.");

        String rol = (String) u.get("rol");
        Yo yo = new Yo(usuarioId, rol, perfil(usuarioId, rol), datos.getId());

        Roles roles = metodo.getMethodAnnotation(Roles.class);
        if (roles == null) roles = metodo.getBeanType().getAnnotation(Roles.class);
        if (roles != null && Arrays.stream(roles.value()).noneMatch(rol::equals)) {
            throw ErrorApi.prohibido("Tu usuario (" + rol + ") no puede hacer esto.");
        }
        req.setAttribute(Yo.ATRIBUTO, yo);
        return true;
    }

    /** Id de la ficha de cliente, monitor o nutricionista. */
    private long perfil(long usuarioId, String rol) {
        String tabla = switch (rol) {
            case "cliente" -> "clientes";
            case "monitor" -> "monitores";
            case "nutricionista" -> "nutricionistas";
            default -> null;
        };
        return tabla == null ? 0 : bd.numero("SELECT id FROM " + tabla + " WHERE usuario_id = ?", usuarioId);
    }
}
