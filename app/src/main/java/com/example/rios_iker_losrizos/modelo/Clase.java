package com.example.rios_iker_losrizos.modelo;

// Una clase del horario semanal (actividad + monitor + sala + día y hora)
public class Clase {
    public int id, actividadId, monitorId, salaId, diaSemana, capacidad;
    public String horaInicio, horaFin, fecha;

    // Datos que se rellenan con JOIN para enseñarlos en pantalla
    public String actividad, monitor, sala, imagen, nivel, descripcion;
    public int ocupadas, duracion;

    public int libres() { return Math.max(0, capacidad - ocupadas); }
    public boolean completa() { return libres() == 0; }
    // Como en la web: quedan 1 o 2 plazas
    public boolean ultimasPlazas() { return libres() > 0 && libres() <= 2; }
}
