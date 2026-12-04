package com.example.rios_iker_losrizos.modelo;

// Una entrada del menú lateral: título, pantalla a la que lleva y su contador
public class Seccion {
    public int titulo;         // texto (R.string...)
    public Class<?> destino;   // Activity que abre
    public String extra;       // dato que se pasa a la pantalla (o null)
    public int contador;       // número que sale a la derecha (0 = nada)

    public Seccion(int titulo, Class<?> destino, String extra, int contador) {
        this.titulo = titulo;
        this.destino = destino;
        this.extra = extra;
        this.contador = contador;
    }
}
