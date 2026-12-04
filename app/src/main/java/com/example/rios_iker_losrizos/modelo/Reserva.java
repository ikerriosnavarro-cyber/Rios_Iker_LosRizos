package com.example.rios_iker_losrizos.modelo;

/**
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Reserva {
    public int id, clienteId, claseId;
    public String estado, creadaEn;

    /**
     * Datos para enseñar (JOIN)
     */
    public String cliente, actividad, monitor, sala, fecha, hora, imagen, horaInicio, horaFin;
    public int diaSemana;
}
