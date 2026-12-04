package com.example.rios_iker_losrizos.adaptadores;

/**
 * Lo que se enseña en una tarjeta de cualquier lista.
 * Cada pantalla rellena solo lo que necesita (lo que se queda vacío no se ve).
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Tarjeta {
    /** id del registro (reserva, clase, cliente...) */
    public int id;
    /** imagen (0 = sin foto) */
    public int foto;
    /** iniciales en un círculo */
    public String avatar = "";
    public String titulo = "", derecha = "", subtitulo = "", detalle = "", fecha = "";
    /** barra de plazas (-1 = sin barra) */
    public int ocupadas = -1, capacidad = 0;
    /** etiqueta de color: ok, warn, bad, primary o neutro */
    public String etiqueta = "", tono = "neutro";
    public String etiqueta2 = "", tono2 = "neutro";
    /** texto naranja de la derecha (por ejemplo "RESERVAR") */
    public String accion = "";
    /** tarjeta en gris (clases pasadas, canceladas...) */
    public boolean apagada;

    /**
     * Crea una tarjeta con su id y su título.
     * @param id id del registro que representa
     * @param titulo texto principal
     */
    public Tarjeta(int id, String titulo) {
        this.id = id;
        this.titulo = titulo;
    }
}
