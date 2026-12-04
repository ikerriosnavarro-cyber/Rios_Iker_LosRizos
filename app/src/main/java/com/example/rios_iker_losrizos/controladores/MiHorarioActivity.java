package com.example.rios_iker_losrizos.controladores;

import android.app.Activity;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Horario semanal del monitor en cuadrícula de 07:00 a 21:00 (routes/monitor.horario.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class MiHorarioActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.mi_horario; }

    @Override
    protected String rol() { return "monitor"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        ArrayList<Clase> mias = bd.listaClases(0, 0, yo.idPerfil, "");
        int minutos = 0;
        for (Clase k : mias) minutos += k.duracion;
        Utilidades.tituloSeccion(this, c, getString(R.string.mi_horario),
                getString(R.string.n_clases_horas, mias.size(), String.format(Locale.US, "%.1f", minutos / 60.0)));
        Utilidades.texto(this, c, "■ " + getString(R.string.hora_ocupada) + "     □ " + getString(R.string.hora_libre), 2);
        rejilla(this, c, mias, false);
    }

    /**
     * ¿Tiene el monitor clase en esa hora de ese día? (misma regla que la web)
     */
    public static Clase claseEn(ArrayList<Clase> clases, int dia, String hora) {
        for (Clase k : clases) {
            if (k.diaSemana == dia && k.horaInicio.compareTo(hora.substring(0, 2) + ":59") < 0 && k.horaFin.compareTo(hora) > 0) {
                return k;
            }
        }
        return null;
    }

    /**
     * Dibuja la cuadrícula de la semana (15 horas x 7 días). La usa también Disponibilidad.
     * disponibilidad = true pinta 🔴 / 🟢 en vez del nombre de la clase. Devuelve las horas ocupadas.
     */
    public static int rejilla(Activity a, LinearLayout contenedor, ArrayList<Clase> clases, boolean disponibilidad) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        LinearLayout panel = Utilidades.panel(a, contenedor);
        panel.setPadding(Utilidades.dp(a, 8), Utilidades.dp(a, 8), Utilidades.dp(a, 8), Utilidades.dp(a, 8));
        panel.addView(hs);
        LinearLayout tabla = new LinearLayout(a);
        tabla.setOrientation(LinearLayout.VERTICAL);
        hs.addView(tabla);
        int hoy = Utilidades.diaSemanaHoy();
        int ancho = Utilidades.dp(a, disponibilidad ? 44 : 78), alto = Utilidades.dp(a, disponibilidad ? 34 : 46);
        int ocupadas = 0;

        // Fila de los días
        LinearLayout cab = new LinearLayout(a);
        tabla.addView(cab);
        cab.addView(new TextView(a), new LinearLayout.LayoutParams(Utilidades.dp(a, 48), -2));
        for (int d = 1; d <= 7; d++) {
            TextView tv = celda(a, cab, Utilidades.diaCorto(a, d).toUpperCase(Locale.getDefault()), ancho, Utilidades.dp(a, 26));
            tv.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
            tv.setTextColor(a.getColor(d == hoy ? R.color.naranja : R.color.texto_suave));
            if (d == hoy) tv.setBackgroundResource(R.drawable.etiqueta_primary);
        }
        // Una fila por hora
        for (int h = 7; h <= 21; h++) {
            String hora = String.format(Locale.US, "%02d:00", h);
            LinearLayout fila = new LinearLayout(a);
            tabla.addView(fila);
            TextView tvHora = new TextView(a);
            tvHora.setText(hora);
            tvHora.setTextSize(10);
            tvHora.setTypeface(android.graphics.Typeface.MONOSPACE);
            tvHora.setTextColor(a.getColor(R.color.texto_suave));
            tvHora.setGravity(Gravity.CENTER_VERTICAL);
            fila.addView(tvHora, new LinearLayout.LayoutParams(Utilidades.dp(a, 48), alto));
            for (int d = 1; d <= 7; d++) {
                Clase k = claseEn(clases, d, hora);
                if (k != null) ocupadas++;
                TextView tv;
                if (disponibilidad) {
                    tv = celda(a, fila, k != null ? "🔴" : "🟢", ancho, alto);
                    tv.setBackgroundResource(k != null ? R.drawable.etiqueta_bad : R.drawable.etiqueta_ok);
                    tv.setContentDescription(k != null ? a.getString(R.string.ocupado_con, k.actividad) : a.getString(R.string.disponible));
                } else {
                    tv = celda(a, fila, k != null ? k.actividad + "\n" + k.sala : "", ancho, alto);
                    tv.setBackgroundResource(k != null ? R.drawable.etiqueta_primary : R.drawable.bg_caja_gris);
                    tv.setTextColor(a.getColor(R.color.marino));
                }
            }
        }
        return ocupadas;
    }

    private static TextView celda(Activity a, LinearLayout fila, String texto, int ancho, int alto) {
        TextView tv = new TextView(a);
        tv.setText(texto);
        tv.setTextSize(10);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(2);
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ancho, alto);
        int m = Utilidades.dp(a, 2);
        lp.setMargins(m, m, m, m);
        fila.addView(tv, lp);
        return tv;
    }
}
