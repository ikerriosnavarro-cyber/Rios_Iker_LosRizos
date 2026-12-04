package com.example.rios_iker_losrizos.modelo;

// Una persona que entra en la app. Según el rol usa unos campos u otros.
public class Usuario {
    public int id;
    public String email, password, rol, nombre, apellidos, telefono, estado;

    // id en su tabla de perfil (clientes, monitores o nutricionistas)
    public int idPerfil;

    // Campos de cliente
    public String fechaNacimiento = "", fechaAlta = "";
    // Campos de monitor
    public String especialidad = "", descripcion = "", horario = "";
    // Campos de nutricionista (la especialidad la comparte con monitor)
    public String colegiado = "", presentacion = "";

    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }

    public boolean esAdmin() { return rol.equals("admin"); }
    public boolean esCliente() { return rol.equals("cliente"); }
    public boolean esMonitor() { return rol.equals("monitor"); }
    public boolean esNutri() { return rol.equals("nutricionista"); }
    public boolean activo() { return estado.equals("activo"); }
}
