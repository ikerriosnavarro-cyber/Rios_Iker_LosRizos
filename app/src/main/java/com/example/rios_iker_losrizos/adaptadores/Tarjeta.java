package com.example.rios_iker_losrizos.adaptadores;

// Lo que se enseña en una tarjeta de cualquier lista.
// Cada pantalla rellena solo lo que necesita (lo que se queda vacío no se ve).
public class Tarjeta {
    public int id;              // id del registro (reserva, clase, cliente...)
    public int foto;            // imagen (0 = sin foto)
    public String avatar = "";  // iniciales en un círculo
    public String titulo = "", derecha = "", subtitulo = "", detalle = "", fecha = "";
    public int ocupadas = -1, capacidad = 0; // barra de plazas (-1 = sin barra)
    public String etiqueta = "", tono = "neutro";   // etiqueta de color: ok, warn, bad, primary o neutro
    public String etiqueta2 = "", tono2 = "neutro";
    public String accion = "";  // texto naranja de la derecha (por ejemplo "RESERVAR")
    public boolean apagada;     // tarjeta en gris (clases pasadas, canceladas...)

    public Tarjeta(int id, String titulo) {
        this.id = id;
        this.titulo = titulo;
    }
}
