package com.example.rios_iker_losrizos.modelo;

// Una comida dentro de una dieta (tabla dieta_comidas)
public class Comida {
    public int id, dietaId, diaSemana;
    public String momento, alimentos, cantidades, indicaciones;
    public boolean cumplida; // solo para el cliente: si la ha marcado hoy
}
