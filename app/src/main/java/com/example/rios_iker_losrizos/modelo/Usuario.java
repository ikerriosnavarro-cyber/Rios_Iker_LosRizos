package com.example.rios_iker_losrizos.modelo;

/**
 * Una persona que entra en la app. Según el rol usa unos campos u otros.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Usuario {
    public int id;
    public String email, password, rol, nombre, apellidos, telefono, estado;

    /**
     * id en su tabla de perfil (clientes, monitores o nutricionistas)
     */
    public int idPerfil;

    /**
     * Campos de cliente
     */
    public String fechaNacimiento = "", fechaAlta = "";
    /**
     * Campos de monitor
     */
    public String especialidad = "", descripcion = "", horario = "";
    /**
     * Campos de nutricionista (la especialidad la comparte con monitor)
     */
    public String colegiado = "", presentacion = "";

    /**
     * Nombre y apellidos juntos.
     * @return nombre completo
     */
    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }

    /**
     * @return true si es administrador
     */
    public boolean esAdmin() { return rol.equals("admin"); }
    /**
     * @return true si es cliente
     */
    public boolean esCliente() { return rol.equals("cliente"); }
    /**
     * @return true si es monitor
     */
    public boolean esMonitor() { return rol.equals("monitor"); }
    /**
     * @return true si es nutricionista
     */
    public boolean esNutri() { return rol.equals("nutricionista"); }
    /**
     * @return true si la cuenta está activa (los inactivos no pueden entrar)
     */
    public boolean activo() { return estado.equals("activo"); }
}
