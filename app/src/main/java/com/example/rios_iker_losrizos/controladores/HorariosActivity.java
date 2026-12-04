package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.TarjetaAdapter;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Horarios del centro: la semana entera, día a día (routes/cliente.horarios.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class HorariosActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.horarios; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        Utilidades.tituloSeccion(this, c, getString(R.string.horarios_centro), getString(R.string.horarios_centro_desc));
        int hoy = Utilidades.diaSemanaHoy();
        for (int dia = 1; dia <= 7; dia++) {
            LinearLayout p = Utilidades.panel(this, c);
            if (dia == hoy) p.setBackgroundResource(R.drawable.bg_puntos); // el día de hoy resaltado
            // Cabecera del día con la etiqueta "Hoy"
            LinearLayout cab = new LinearLayout(this);
            cab.setGravity(android.view.Gravity.CENTER_VERTICAL);
            p.addView(cab);
            TextView tvDia = Utilidades.texto(this, cab, Utilidades.nombreDia(this, dia), 1);
            tvDia.setTextSize(17);
            if (dia == hoy) {
                TextView et = new TextView(this);
                cab.addView(et);
                ((LinearLayout.LayoutParams) et.getLayoutParams()).setMarginStart(Utilidades.dp(this, 8));
                et.setPadding(Utilidades.dp(this, 10), Utilidades.dp(this, 2), Utilidades.dp(this, 10), Utilidades.dp(this, 2));
                et.setTextSize(11);
                TarjetaAdapter.ponerEtiqueta(et, getString(R.string.hoy), "primary");
            }
            ArrayList<Clase> delDia = bd.listaClases(dia, 0, 0, "");
            if (delDia.isEmpty()) {
                Utilidades.texto(this, p, getString(R.string.sin_clases), 2);
            }
            for (Clase k : delDia) {
                View fila = LayoutInflater.from(this).inflate(R.layout.fila_horario, p, false);
                ((TextView) fila.findViewById(R.id.tvActividadFila)).setText(k.actividad);
                ((TextView) fila.findViewById(R.id.tvHoraFila)).setText(k.horaInicio);
                ((TextView) fila.findViewById(R.id.tvDatosFila)).setText(getString(R.string.dos_datos, k.monitor, k.sala));
                TarjetaAdapter.ponerEtiqueta(fila.findViewById(R.id.tvEtiquetaFila),
                        k.completa() ? getString(R.string.completa) : getString(R.string.libres_de, k.libres(), k.capacidad),
                        k.completa() ? "bad" : k.ultimasPlazas() ? "warn" : "ok");
                p.addView(fila);
            }
        }
    }
}
