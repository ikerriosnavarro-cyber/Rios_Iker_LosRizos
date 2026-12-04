package com.example.rios_iker_losrizos.modelo;

import com.example.rios_iker_losrizos.R;

/**
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Actividad {
    public int id, duracion, capacidadMaxima;
    public String nombre, descripcion, nivel, imagen, estado;

    /**
     * Cada actividad tiene una foto (copiadas de la web)
     */
    public static int fotoDe(String imagen) {
        if (imagen == null) return R.drawable.logo;
        switch (imagen) {
            case "spinning": return R.drawable.act_spinning;
            case "yoga": return R.drawable.act_yoga;
            case "pilates": return R.drawable.act_pilates;
            case "crossfit": return R.drawable.act_crossfit;
            case "zumba": return R.drawable.act_zumba;
            case "funcional": return R.drawable.act_funcional;
            case "gap": return R.drawable.act_gap;
            case "bodypump": return R.drawable.act_bodypump;
            case "boxeo": return R.drawable.act_boxeo;
            case "aquagym": return R.drawable.act_aquagym;
            default: return R.drawable.logo;
        }
    }

    @Override
    public String toString() { return nombre; } // para los Spinner
}
