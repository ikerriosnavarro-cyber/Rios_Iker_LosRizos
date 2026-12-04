package com.example.rios_iker_losrizos.controladores;

import android.widget.LinearLayout;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.TreeMap;

// Indicadores del centro (routes/admin.estadisticas.tsx)
public class EstadisticasActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.estadisticas; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        Utilidades.tituloSeccion(this, c, getString(R.string.estadisticas), getString(R.string.indicadores_centro));
        int total = bd.numero("SELECT COUNT(*) FROM reservas");
        int canceladas = bd.numero("SELECT COUNT(*) FROM reservas WHERE estado = 'cancelada'");
        int asistio = bd.numero("SELECT COUNT(*) FROM reservas WHERE estado = 'asistio'");
        int noAsistio = bd.numero("SELECT COUNT(*) FROM reservas WHERE estado = 'no_asistio'");
        int confirmadas = bd.numero("SELECT COUNT(*) FROM reservas WHERE estado = 'confirmada'");
        int asistencia = asistio + noAsistio == 0 ? 0 : Math.round(asistio * 100f / (asistio + noAsistio));
        int cancelacion = total == 0 ? 0 : Math.round(canceladas * 100f / total);

        ArrayList<Clase> clases = bd.listaClases(0, 0, 0, "");
        int cap = 0, ocu = 0;
        int[] porDia = new int[7];
        TreeMap<String, Integer> porHora = new TreeMap<>(); // ordenado por hora
        for (Clase k : clases) {
            cap += k.capacidad;
            ocu += k.ocupadas;
            porDia[k.diaSemana - 1] += k.ocupadas;
            Integer v = porHora.get(k.horaInicio);
            porHora.put(k.horaInicio, (v == null ? 0 : v) + k.ocupadas);
        }
        int ocupacion = cap == 0 ? 0 : Math.round(ocu * 100f / cap);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.reservas_dia), String.valueOf(Math.round(ocu / 7f)), getString(R.string.media_semanal), ""},
                {getString(R.string.reservas_semana_stat), String.valueOf(ocu), "", ""},
                {getString(R.string.reservas_totales), String.valueOf(total), "", ""},
                {getString(R.string.ocupacion_media), ocupacion + "%", "", String.valueOf(ocupacion)},
                {getString(R.string.asistencia), asistencia + "%", "", String.valueOf(asistencia)},
                {getString(R.string.cancelaciones), cancelacion + "%", Utilidades.plural(this, R.plurals.n_reservas, 1, canceladas), ""},
        });

        // Reservas por día
        LinearLayout p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.reservas_por_dia), getString(R.string.semana_en_curso));
        String[] dias = new String[7];
        for (int d = 1; d <= 7; d++) dias[d - 1] = Utilidades.diaCorto(this, d);
        Utilidades.grafica(this, grafica(p), dias, porDia, R.color.naranja, "");

        // Horarios con mayor demanda
        p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.horarios_demanda), getString(R.string.reservas_por_franja));
        String[] horas = porHora.keySet().toArray(new String[0]);
        int[] vh = new int[horas.length];
        for (int i = 0; i < horas.length; i++) vh[i] = porHora.get(horas[i]);
        Utilidades.grafica(this, grafica(p), horas, vh, R.color.azul, "");

        // Actividades más populares
        ArrayList<Actividad> actividades = bd.listaActividades();
        String[] nombres = new String[actividades.size()];
        int[] reservas = new int[actividades.size()];
        for (int i = 0; i < actividades.size(); i++) {
            nombres[i] = actividades.get(i).nombre;
            for (Clase k : clases) if (k.actividadId == actividades.get(i).id) reservas[i] += k.ocupadas;
        }
        p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.actividades_populares), getString(R.string.reservas_acumuladas));
        int[][] top = AdminInicioActivity.ordenar(nombres, reservas, 6);
        Utilidades.grafica(this, grafica(p), AdminInicioActivity.nombresDe(nombres, top[0]), top[1], R.color.naranja, "");

        // Estado de las reservas (en la web era una gráfica de quesitos)
        p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.estado_reservas), getString(R.string.distribucion_global));
        LinearLayout g = grafica(p);
        Utilidades.grafica(this, g, new String[]{getString(R.string.confirmadas)}, new int[]{confirmadas}, R.color.naranja, "");
        LinearLayout g2 = grafica(p);
        Utilidades.grafica(this, g2, new String[]{getString(R.string.estado_asistio)}, new int[]{asistio}, R.color.verde, "");
        LinearLayout g3 = grafica(p);
        Utilidades.grafica(this, g3, new String[]{getString(R.string.estado_no_asistio)}, new int[]{noAsistio}, R.color.ambar, "");
        LinearLayout g4 = grafica(p);
        Utilidades.grafica(this, g4, new String[]{getString(R.string.canceladas)}, new int[]{canceladas}, R.color.rojo, "");
        // Las cuatro barras usan el total como 100 % para poder compararlas
        escalar(new LinearLayout[]{g, g2, g3, g4}, new int[]{confirmadas, asistio, noAsistio, canceladas}, total);

        // Clientes nuevos por mes
        p = Utilidades.panel(this, c);
        String anio = Utilidades.hoy().substring(0, 4);
        Utilidades.tituloSeccion(this, p, getString(R.string.clientes_nuevos_mes), getString(R.string.altas_registradas));
        int mesActual = Integer.parseInt(Utilidades.hoy().substring(5, 7));
        String[] meses = new String[mesActual];
        int[] altas = new int[mesActual];
        String[] nombresMes = new java.text.DateFormatSymbols(getResources().getConfiguration().getLocales().get(0)).getShortMonths();
        for (int m = 1; m <= mesActual; m++) {
            meses[m - 1] = nombresMes[m - 1];
            altas[m - 1] = bd.numero("SELECT COUNT(*) FROM clientes WHERE substr(fecha_alta, 1, 7) = ?", anio + "-" + (m < 10 ? "0" + m : "" + m));
        }
        Utilidades.grafica(this, grafica(p), meses, altas, R.color.azul, "");
    }

    private LinearLayout grafica(LinearLayout panel) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        panel.addView(g);
        return g;
    }

    // Cambia el ancho de cada barra para que el máximo sea el total de reservas
    private void escalar(LinearLayout[] graficas, int[] valores, int total) {
        for (int i = 0; i < graficas.length; i++) {
            LinearLayout fila = (LinearLayout) graficas[i].getChildAt(0);
            LinearLayout pista = (LinearLayout) fila.getChildAt(1);
            ((LinearLayout.LayoutParams) pista.getChildAt(0).getLayoutParams()).weight = Math.max(0.001f, valores[i]);
            ((LinearLayout.LayoutParams) pista.getChildAt(1).getLayoutParams()).weight = Math.max(0.001f, total - valores[i]);
        }
    }
}
