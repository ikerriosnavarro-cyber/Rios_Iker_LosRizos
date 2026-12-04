package com.example.rios_iker_losrizos.modelo;

/**
 * Una clase del horario semanal (actividad + monitor + sala + día y hora)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Clase {
    public int id, actividadId, monitorId, salaId, diaSemana, capacidad;
    public String horaInicio, horaFin, fecha;

    /**
     * Datos que se rellenan con JOIN para enseñarlos en pantalla
     */
    public String actividad, monitor, sala, imagen, nivel, descripcion;
    public int ocupadas, duracion;

    /**
     * Plazas libres de la clase.
     * @return plazas que quedan (nunca negativo)
     */
    public int libres() { return Math.max(0, capacidad - ocupadas); }
    /**
     * Indica si la clase está llena.
     * @return true si no quedan plazas
     */
    public boolean completa() { return libres() == 0; }
    /**
     * Como en la web: quedan 1 o 2 plazas
     */
    public boolean ultimasPlazas() { return libres() > 0 && libres() <= 2; }
}
