package com.losrizos.api.error;

import org.springframework.http.HttpStatus;

/**
 * Error controlado de la API: lleva el código HTTP y un mensaje claro para el móvil.
 * Por ejemplo: 409 "La clase está completa".
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class ErrorApi extends RuntimeException {

    private final HttpStatus estado;

    /**
     * @param estado código HTTP (400, 401, 403, 404, 409...)
     * @param mensaje texto que verá el usuario
     */
    public ErrorApi(HttpStatus estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    /** @return el código HTTP */
    public HttpStatus getEstado() {
        return estado;
    }

    /** 400: los datos no son válidos. @param m mensaje @return el error */
    public static ErrorApi datos(String m) { return new ErrorApi(HttpStatus.BAD_REQUEST, m); }

    /** 401: falta el token o no vale. @param m mensaje @return el error */
    public static ErrorApi sinSesion(String m) { return new ErrorApi(HttpStatus.UNAUTHORIZED, m); }

    /** 403: el rol no puede hacer esto. @param m mensaje @return el error */
    public static ErrorApi prohibido(String m) { return new ErrorApi(HttpStatus.FORBIDDEN, m); }

    /** 404: no existe. @param m mensaje @return el error */
    public static ErrorApi noExiste(String m) { return new ErrorApi(HttpStatus.NOT_FOUND, m); }

    /** 409: choca con otra cosa (clase llena, correo repetido...). @param m mensaje @return el error */
    public static ErrorApi conflicto(String m) { return new ErrorApi(HttpStatus.CONFLICT, m); }
}
