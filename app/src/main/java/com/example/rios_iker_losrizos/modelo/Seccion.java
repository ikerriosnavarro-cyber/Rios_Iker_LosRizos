package com.example.rios_iker_losrizos.modelo;

/**
 * Una entrada del menú lateral: título, pantalla a la que lleva y su contador
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Seccion {
    /** texto (R.string...) */
    public int titulo;
    /** Activity que abre */
    public Class<?> destino;
    /** dato que se pasa a la pantalla (o null) */
    public String extra;
    /** número que sale a la derecha (0 = nada) */
    public int contador;

    /**
     * Crea una sección del menú lateral.
     * @param titulo texto (R.string...)
     * @param destino pantalla que abre
     * @param extra dato que se pasa a la pantalla (o null)
     * @param contador número de la derecha (0 = nada)
     */
    public Seccion(int titulo, Class<?> destino, String extra, int contador) {
        this.titulo = titulo;
        this.destino = destino;
        this.extra = extra;
        this.contador = contador;
    }
}
