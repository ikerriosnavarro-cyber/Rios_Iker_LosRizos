package com.losrizos.api.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/**
 * Crea y comprueba los JWT (JSON Web Token).
 * <p>Un JWT es un texto con tres partes separadas por puntos: cabecera, datos y firma.
 * Los datos dicen quién eres (tu id y tu rol) y hasta cuándo vale. La firma se hace con
 * una clave secreta que solo conoce el servidor (variable de entorno JWT_SECRET), así que
 * nadie puede cambiar los datos sin que se note.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Component
public class Jwt {

    private static final Logger LOG = LoggerFactory.getLogger(Jwt.class);

    private final SecretKey clave;
    private final long horas;

    /**
     * @param secreto clave secreta (JWT_SECRET, mínimo 32 caracteres)
     * @param horas horas que dura la sesión
     */
    public Jwt(@Value("${losrizos.jwt.secret:}") String secreto, @Value("${losrizos.jwt.horas:720}") long horas) {
        if (secreto == null || secreto.length() < 32) {
            // Sin clave (por ejemplo, la primera vez en local): se inventa una al azar.
            // Funciona, pero al reiniciar la API todos tienen que volver a entrar.
            byte[] azar = new byte[48];
            new SecureRandom().nextBytes(azar);
            secreto = Base64.getEncoder().encodeToString(azar);
            LOG.warn("JWT_SECRET no está configurada (o tiene menos de 32 caracteres): uso una clave temporal.");
        }
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.horas = horas;
    }

    /** @return segundos que dura un token */
    public long segundos() {
        return horas * 3600;
    }

    /**
     * Crea un token nuevo.
     * @param jti identificador único del token (se guarda en la tabla sesiones)
     * @param usuarioId id del usuario
     * @param rol su rol
     * @return el token firmado
     */
    public String crear(String jti, long usuarioId, String rol) {
        Instant ahora = Instant.now();
        return Jwts.builder()
                .id(jti)
                .subject(String.valueOf(usuarioId))
                .claim("rol", rol)
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(ahora.plusSeconds(segundos())))
                .signWith(clave)
                .compact();
    }

    /** @return un identificador nuevo para un token */
    public static String nuevoJti() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Comprueba la firma y la caducidad.
     * @param token el texto que manda el móvil
     * @return los datos del token, o null si no vale
     */
    public Claims leer(String token) {
        try {
            return Jwts.parser().verifyWith(clave).build().parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
