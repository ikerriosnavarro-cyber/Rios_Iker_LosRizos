package com.example.rios_iker_losrizos.modelo;

/**
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Dieta {
    public int id, nutricionistaId;
    public String nombre, objetivo, observaciones, estado;
    /**
     * Si viene de una asignación a un cliente
     */
    public int asignacionId;
    public String fechaInicio;

    @Override
    public String toString() { return nombre; }
}
