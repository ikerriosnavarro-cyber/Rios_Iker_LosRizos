package com.example.rios_iker_losrizos.modelo;

/**
 * Una comida dentro de una dieta (tabla dieta_comidas)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Comida {
    public int id, dietaId, diaSemana;
    public String momento, alimentos, cantidades, indicaciones;
    /** solo para el cliente: si la ha marcado hoy */
    public boolean cumplida;
}
