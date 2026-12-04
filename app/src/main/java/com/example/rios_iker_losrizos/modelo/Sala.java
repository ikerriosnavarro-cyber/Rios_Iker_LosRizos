package com.example.rios_iker_losrizos.modelo;

public class Sala {
    public int id, capacidad;
    public String nombre, ubicacion, equipamiento, estado;

    @Override
    public String toString() { return nombre; }
}
