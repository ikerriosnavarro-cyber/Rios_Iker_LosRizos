package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.widget.LinearLayout;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Inicio del monitor (routes/monitor.index.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class MonitorInicioActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.inicio; }

    @Override
    protected String rol() { return "monitor"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        int hoy = Utilidades.diaSemanaHoy();
        String ahora = Utilidades.horaActual();
        ArrayList<Clase> mias = bd.listaClases(0, 0, yo.idPerfil, "");
        ArrayList<Clase> deHoy = new ArrayList<>();
        int minutosSemana = 0, alumnosHoy = 0;
        Clase proxima = null;
        for (Clase k : mias) {
            minutosSemana += k.duracion;
            if (k.diaSemana == hoy) {
                deHoy.add(k);
                alumnosHoy += k.ocupadas;
                if (proxima == null && k.horaInicio.compareTo(ahora) >= 0) proxima = k;
            }
        }
        // Próxima hora libre (como en la web)
        String libre;
        if (proxima != null) {
            libre = getString(R.string.desde_hora, proxima.horaFin);
            for (Clase k : deHoy) {
                if (k.horaInicio.compareTo(proxima.horaInicio) > 0) {
                    libre = k.horaInicio;
                    break;
                }
            }
        } else if (!deHoy.isEmpty()) {
            libre = getString(R.string.desde_hora, deHoy.get(deHoy.size() - 1).horaFin);
        } else {
            libre = getString(R.string.todo_el_dia);
        }

        LinearLayout saludo = Utilidades.panel(this, c);
        Utilidades.texto(this, saludo, getString(R.string.hola_nombre, yo.nombre), 1);
        Utilidades.texto(this, saludo, Utilidades.plural(this, R.plurals.monitor_saludo, 3, yo.especialidad,
                Utilidades.nombreDia(this, hoy), deHoy.size()), 2);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.clases_de_hoy), String.valueOf(deHoy.size()), getString(R.string.n_en_semana, mias.size()), ""},
                {getString(R.string.proxima_clase), proxima == null ? "—" : proxima.horaInicio,
                        proxima == null ? getString(R.string.sin_clases_pendientes) : proxima.actividad, ""},
                {getString(R.string.alumnos_de_hoy), String.valueOf(alumnosHoy), "", ""},
                {getString(R.string.horas_semanales), String.format(Locale.US, "%.1f h", minutosSemana / 60.0), "", ""},
                {getString(R.string.proxima_hora_libre), libre, "", ""},
        });

        Utilidades.tituloSeccion(this, c, getString(R.string.mis_clases_de_hoy), Utilidades.nombreDia(this, hoy));
        if (deHoy.isEmpty()) {
            Utilidades.vacio(this, c, getString(R.string.hoy_sin_clases_monitor));
        } else {
            ArrayList<Tarjeta> lista = new ArrayList<>();
            for (Clase k : deHoy) {
                Tarjeta t = Tarjetas.clase(this, k);
                t.subtitulo = k.sala;
                t.fecha = "";
                if (k.completa()) t.etiqueta = getString(R.string.completa);
                lista.add(t);
            }
            Utilidades.pintarTarjetas(this, c, lista, null);
        }
        Utilidades.boton(this, c, getString(R.string.ver_todas_mis_clases), R.layout.boton_suave,
                v -> startActivity(new Intent(this, MonitorClasesActivity.class)));
    }
}
