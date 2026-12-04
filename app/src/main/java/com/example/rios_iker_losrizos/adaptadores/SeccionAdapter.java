package com.example.rios_iker_losrizos.adaptadores;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Seccion;

import java.util.ArrayList;

/**
 * Pinta las secciones del menú lateral. La sección en la que estás sale en naranja.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class SeccionAdapter extends ArrayAdapter<Seccion> {

    private final int activa;

    /**
     * Crea el adaptador del menú lateral.
     * @param context pantalla donde se pinta
     * @param secciones secciones del menú del rol
     * @param activa posición de la sección actual (sale en naranja)
     */
    public SeccionAdapter(Context context, ArrayList<Seccion> secciones, int activa) {
        super(context, 0, secciones);
        this.activa = activa;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.fila_menu, parent, false);
        }
        Seccion s = getItem(position);
        TextView tvSeccion = convertView.findViewById(R.id.tvSeccion);
        TextView tvContador = convertView.findViewById(R.id.tvContador);
        tvSeccion.setText(s.titulo);
        tvContador.setText(s.contador > 0 ? String.valueOf(s.contador) : "");

        boolean esActiva = position == activa;
        convertView.setBackgroundResource(esActiva ? R.drawable.bg_seccion_activa : 0);
        int color = getContext().getColor(esActiva ? R.color.naranja : R.color.texto_suave);
        tvSeccion.setTextColor(color);
        tvContador.setTextColor(color);
        tvSeccion.setTypeface(null, esActiva ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        return convertView;
    }
}
