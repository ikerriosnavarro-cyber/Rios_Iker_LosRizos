package com.example.rios_iker_losrizos.adaptadores;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;

import java.util.ArrayList;

/**
 * Adaptador de todas las listas de la app: pinta cada Tarjeta con el layout fila_tarjeta
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class TarjetaAdapter extends ArrayAdapter<Tarjeta> {

    /**
     * Crea el adaptador de tarjetas.
     * @param context pantalla donde se pinta la lista
     * @param tarjetas tarjetas que se van a enseñar
     */
    public TarjetaAdapter(Context context, ArrayList<Tarjeta> tarjetas) {
        super(context, 0, tarjetas);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(getContext()).inflate(R.layout.fila_tarjeta, parent, false);
        }
        Tarjeta t = getItem(position);
        convertView.setClipToOutline(true); // para que la foto respete las esquinas redondeadas
        convertView.setAlpha(t.apagada ? 0.6f : 1f);

        ImageView ivFoto = convertView.findViewById(R.id.ivFoto);
        if (t.foto != 0) {
            ivFoto.setImageResource(t.foto);
            ivFoto.setVisibility(View.VISIBLE);
        } else {
            ivFoto.setVisibility(View.GONE);
        }

        poner(convertView.findViewById(R.id.tvAvatar), t.avatar);
        poner(convertView.findViewById(R.id.tvTitulo), t.titulo);
        poner(convertView.findViewById(R.id.tvDerecha), t.derecha);
        poner(convertView.findViewById(R.id.tvSubtitulo), t.subtitulo);
        poner(convertView.findViewById(R.id.tvDetalle), t.detalle);
        poner(convertView.findViewById(R.id.tvFecha), t.fecha);
        poner(convertView.findViewById(R.id.tvAccion), t.accion);
        ponerEtiqueta(convertView.findViewById(R.id.tvEtiqueta), t.etiqueta, t.tono);
        ponerEtiqueta(convertView.findViewById(R.id.tvEtiqueta2), t.etiqueta2, t.tono2);
        boolean hayPie = !t.etiqueta.isEmpty() || !t.accion.isEmpty();
        convertView.findViewById(R.id.filaPie).setVisibility(hayPie ? View.VISIBLE : View.GONE);

        // Barra de plazas: verde, ámbar si quedan pocas y roja si está llena
        View filaBarra = convertView.findViewById(R.id.filaBarra);
        if (t.ocupadas >= 0 && t.capacidad > 0) {
            filaBarra.setVisibility(View.VISIBLE);
            ProgressBar pb = convertView.findViewById(R.id.pbPlazas);
            int porcentaje = Math.min(100, t.ocupadas * 100 / t.capacidad);
            pb.setProgress(porcentaje);
            int color = porcentaje >= 100 ? R.color.rojo : (t.capacidad - t.ocupadas <= 2 ? R.color.ambar : R.color.verde);
            pb.setProgressTintList(ColorStateList.valueOf(getContext().getColor(color)));
            ((TextView) convertView.findViewById(R.id.tvPlazas)).setText(getContext().getString(R.string.fraccion, t.ocupadas, t.capacidad));
        } else {
            filaBarra.setVisibility(View.GONE);
        }
        return convertView;
    }

    /**
     * Pone el texto y oculta el TextView si está vacío
     */
    private void poner(TextView tv, String texto) {
        tv.setText(texto);
        tv.setVisibility(texto == null || texto.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /**
     * Etiqueta con el color de su tono (como el componente Etiqueta de la web)
     */
    public static void ponerEtiqueta(TextView tv, String texto, String tono) {
        if (texto == null || texto.isEmpty()) {
            tv.setVisibility(View.GONE);
            return;
        }
        tv.setVisibility(View.VISIBLE);
        tv.setText(texto);
        int fondo, color;
        switch (tono) {
            case "ok": fondo = R.drawable.etiqueta_ok; color = R.color.verde; break;
            case "warn": fondo = R.drawable.etiqueta_warn; color = R.color.ambar; break;
            case "bad": fondo = R.drawable.etiqueta_bad; color = R.color.rojo; break;
            case "primary": fondo = R.drawable.etiqueta_primary; color = R.color.naranja; break;
            default: fondo = R.drawable.etiqueta_neutro; color = R.color.texto_suave;
        }
        tv.setBackgroundResource(fondo);
        tv.setTextColor(tv.getContext().getColor(color));
    }
}
