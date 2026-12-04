package com.losrizos.api.seguridad;

import com.losrizos.api.error.ErrorApi;

/**
 * El usuario que hace la petición (sale del token). Lo reciben los controladores
 * para saber quién es y qué ficha tiene (cliente, monitor o nutricionista).
 *
 * @param usuarioId id en la tabla usuarios
 * @param rol admin, monitor, cliente o nutricionista
 * @param perfilId id en su tabla de perfil (clientes, monitores o nutricionistas); 0 si es admin
 * @param jti identificador del token (para cerrar la sesión)
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public record Yo(long usuarioId, String rol, long perfilId, String jti) {

    /** Nombre del atributo de la petición donde lo deja el filtro. */
    public static final String ATRIBUTO = "losrizos.yo";

    /** @return true si es administrador */
    public boolean esAdmin() { return "admin".equals(rol); }

    /** @return true si es cliente */
    public boolean esCliente() { return "cliente".equals(rol); }

    /** @return true si es monitor */
    public boolean esMonitor() { return "monitor".equals(rol); }

    /** @return true si es nutricionista */
    public boolean esNutri() { return "nutricionista".equals(rol); }

    /**
     * Para pantallas del cliente: devuelve su id de cliente o da error 403.
     * @return id en la tabla clientes
     */
    public long clienteId() {
        if (!esCliente()) throw ErrorApi.prohibido("Solo los clientes pueden hacer esto.");
        return perfilId;
    }

    /** @return id en la tabla nutricionistas (403 si no es nutricionista) */
    public long nutriId() {
        if (!esNutri()) throw ErrorApi.prohibido("Solo los nutricionistas pueden hacer esto.");
        return perfilId;
    }

    /** @return id en la tabla monitores (403 si no es monitor) */
    public long monitorId() {
        if (!esMonitor()) throw ErrorApi.prohibido("Solo los monitores pueden hacer esto.");
        return perfilId;
    }
}
