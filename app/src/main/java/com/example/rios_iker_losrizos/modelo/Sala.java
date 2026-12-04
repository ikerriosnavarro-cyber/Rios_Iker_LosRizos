package com.example.rios_iker_losrizos.modelo;

/**
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Sala {
    public int id, capacidad;
    public String nombre, ubicacion, equipamiento, estado;

    @Override
    public String toString() { return nombre; }
}
