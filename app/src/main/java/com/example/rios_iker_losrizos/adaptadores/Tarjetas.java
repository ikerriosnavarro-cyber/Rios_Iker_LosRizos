package com.example.rios_iker_losrizos.adaptadores;

import android.content.Context;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

/**
 * Convierte clases y reservas en tarjetas, porque se enseñan igual en muchas pantallas
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Tarjetas {

    /**
     * Clase con hora, monitor · sala, barra de plazas y etiqueta de plazas libres
     */
    public static Tarjeta clase(Context c, Clase k) {
        Tarjeta t = new Tarjeta(k.id, k.actividad);
        t.derecha = k.horaInicio + "–" + k.horaFin;
        t.subtitulo = k.monitor + " · " + k.sala;
        t.fecha = Utilidades.fechaLarga(c, k.fecha);
        t.ocupadas = k.ocupadas;
        t.capacidad = k.capacidad;
        etiquetaPlazas(c, t, k);
        return t;
    }

    /**
     * COMPLETA (rojo), Últimas plazas (ámbar) o N plazas libres (verde)
     */
    public static void etiquetaPlazas(Context c, Tarjeta t, Clase k) {
        if (k.completa()) {
            t.etiqueta = c.getString(R.string.completa_mayus);
            t.tono = "bad";
        } else if (k.ultimasPlazas()) {
            t.etiqueta = c.getString(R.string.ultimas_plazas);
            t.tono = "warn";
        } else {
            t.etiqueta = Utilidades.plural(c, R.plurals.plazas_libres, 1, k.libres());
            t.tono = "ok";
        }
    }

    /**
     * Reserva con su estado de color
     */
    public static Tarjeta reserva(Context c, Reserva r) {
        Tarjeta t = new Tarjeta(r.id, r.actividad);
        t.derecha = r.horaInicio + "–" + r.horaFin;
        t.subtitulo = r.monitor + " · " + r.sala;
        t.fecha = Utilidades.fechaLarga(c, r.fecha);
        t.etiqueta = Utilidades.estadoReserva(c, r.estado);
        t.tono = Utilidades.tonoReserva(r.estado);
        t.apagada = r.estado.equals("cancelada");
        return t;
    }

    /**
     * Foto de una clase según la imagen de su actividad
     */
    public static int foto(String imagen) {
        return Actividad.fotoDe(imagen);
    }

    /**
     * ¿La clase ya ha empezado? (fecha + hora de inicio anteriores a ahora)
     */
    public static boolean empezada(String fecha, String horaInicio) {
        return (fecha + " " + horaInicio).compareTo(Utilidades.hoy() + " " + Utilidades.horaActual()) < 0;
    }
}
