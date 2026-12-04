package com.example.rios_iker_losrizos.controladores;

import android.widget.LinearLayout;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Horas libres y ocupadas del monitor (routes/monitor.disponibilidad.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class DisponibilidadActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.disponibilidad; }

    @Override
    protected String rol() { return "monitor"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        Utilidades.tituloSeccion(this, c, getString(R.string.disponibilidad), getString(R.string.disponibilidad_desc));
        ArrayList<Clase> mias = bd.listaClases(0, 0, yo.idPerfil, "");
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);
        // Primero se dibuja la cuadrícula para contar las horas ocupadas
        LinearLayout zonaRejilla = new LinearLayout(this);
        zonaRejilla.setOrientation(LinearLayout.VERTICAL);
        c.addView(zonaRejilla);
        int ocupadas = MiHorarioActivity.rejilla(this, zonaRejilla, mias, true);
        int total = 15 * 7;
        int carga = Math.round(ocupadas * 100f / total);
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.horas_ocupadas), "🔴 " + ocupadas, "", ""},
                {getString(R.string.horas_libres), "🟢 " + (total - ocupadas), "", ""},
                {getString(R.string.clases_semanales), String.valueOf(mias.size()), "", ""},
                {getString(R.string.carga), carga + "%", "", String.valueOf(carga)},
        });
        Utilidades.texto(this, c, getString(R.string.no_dos_clases), 2);
    }
}
