package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.widget.LinearLayout;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Dashboard del administrador (routes/admin.index.tsx). Las gráficas de recharts
 * se dibujan con barras hechas con vistas (Utilidades.grafica).
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class AdminInicioActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.dashboard; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        int hoy = Utilidades.diaSemanaHoy();
        ArrayList<Clase> clases = bd.listaClases(0, 0, 0, "");
        int capacidadTotal = 0, ocupadasTotal = 0, reservasHoy = 0, plazasHoy = 0, completasHoy = 0;
        int[] porDia = new int[7];
        ArrayList<Clase> clasesHoy = new ArrayList<>();
        for (Clase k : clases) {
            capacidadTotal += k.capacidad;
            ocupadasTotal += k.ocupadas;
            porDia[k.diaSemana - 1] += k.ocupadas;
            if (k.diaSemana == hoy) {
                clasesHoy.add(k);
                reservasHoy += k.ocupadas;
                plazasHoy += k.capacidad;
                if (k.completa()) completasHoy++;
            }
        }
        int ocupacion = capacidadTotal == 0 ? 0 : Math.round(ocupadasTotal * 100f / capacidadTotal);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.clientes), String.valueOf(bd.numero("SELECT COUNT(*) FROM clientes")), "", "100"},
                {getString(R.string.monitores), String.valueOf(bd.numero("SELECT COUNT(*) FROM monitores")),
                        Utilidades.plural(this, R.plurals.n_activos, 1, bd.numero("SELECT COUNT(*) FROM monitores m JOIN usuarios u ON u.id = m.usuario_id WHERE u.estado = 'activo'")), ""},
                {getString(R.string.actividades), String.valueOf(bd.numero("SELECT COUNT(*) FROM actividades")),
                        Utilidades.plural(this, R.plurals.n_salas_disponibles, 1, bd.numero("SELECT COUNT(*) FROM salas WHERE estado = 'activo'")), ""},
                {getString(R.string.reservas_hoy), String.valueOf(reservasHoy), Utilidades.plural(this, R.plurals.sobre_n_plazas, 1, plazasHoy), ""},
                {getString(R.string.clases_hoy), String.valueOf(clasesHoy.size()), Utilidades.plural(this, R.plurals.n_completas, 1, completasHoy), ""},
                {getString(R.string.ocupacion), ocupacion + "%", "", String.valueOf(ocupacion)},
        });

        // Reservas por día
        LinearLayout p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.reservas_por_dia), getString(R.string.semana_en_curso));
        String[] dias = new String[7];
        for (int d = 1; d <= 7; d++) dias[d - 1] = Utilidades.diaCorto(this, d);
        Utilidades.grafica(this, grafica(p), dias, porDia, R.color.naranja, "");

        // Evolución de clientes (altas acumuladas del año)
        p = Utilidades.panel(this, c);
        String anio = Utilidades.hoy().substring(0, 4);
        Utilidades.tituloSeccion(this, p, getString(R.string.evolucion_clientes), getString(R.string.altas_acumuladas, anio));
        int mesActual = Integer.parseInt(Utilidades.hoy().substring(5, 7));
        String[] meses = new String[mesActual];
        int[] acumulado = new int[mesActual];
        int suma = 0;
        for (int m = 1; m <= mesActual; m++) {
            suma += bd.numero("SELECT COUNT(*) FROM clientes WHERE substr(fecha_alta, 1, 7) = ?", anio + "-" + (m < 10 ? "0" + m : "" + m));
            acumulado[m - 1] = suma;
            meses[m - 1] = Utilidades.mesCorto(this, m);
        }
        Utilidades.grafica(this, grafica(p), meses, acumulado, R.color.azul, "");

        // Actividades más reservadas y su ocupación
        ArrayList<Actividad> actividades = bd.listaActividades();
        int n = actividades.size();
        String[] nombres = new String[n];
        int[] reservas = new int[n], porcentajes = new int[n];
        for (int i = 0; i < n; i++) {
            int cap = 0, ocu = 0;
            for (Clase k : clases) {
                if (k.actividadId == actividades.get(i).id) {
                    cap += k.capacidad;
                    ocu += k.ocupadas;
                }
            }
            nombres[i] = actividades.get(i).nombre;
            reservas[i] = ocu;
            porcentajes[i] = cap == 0 ? 0 : Math.round(ocu * 100f / cap);
        }
        p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.actividades_mas_reservadas), getString(R.string.reservas_semana));
        int[][] top = ordenar(nombres, reservas, 6);
        Utilidades.grafica(this, grafica(p), nombresDe(nombres, top[0]), top[1], R.color.naranja, "");
        p = Utilidades.panel(this, c);
        Utilidades.tituloSeccion(this, p, getString(R.string.ocupacion_actividades), getString(R.string.porcentaje_ocupadas));
        top = ordenar(nombres, porcentajes, 7);
        Utilidades.grafica(this, grafica(p), nombresDe(nombres, top[0]), top[1], R.color.verde, "%");

        // Clases de hoy
        Utilidades.tituloSeccion(this, c, getString(R.string.clases_de_hoy), Utilidades.nombreDia(this, hoy));
        if (clasesHoy.isEmpty()) {
            Utilidades.vacio(this, c, getString(R.string.hoy_sin_clases));
        } else {
            ArrayList<Tarjeta> lista = new ArrayList<>();
            for (Clase k : clasesHoy) {
                Tarjeta t = Tarjetas.clase(this, k);
                t.derecha = k.horaInicio;
                t.fecha = "";
                if (k.completa()) t.etiqueta = getString(R.string.completa);
                else if (!k.ultimasPlazas()) t.etiqueta = getString(R.string.disponible);
                lista.add(t);
            }
            Utilidades.pintarTarjetas(this, c, lista, null);
        }
        Utilidades.boton(this, c, getString(R.string.gestionar_horarios), R.layout.boton_suave,
                v -> startActivity(new Intent(this, AdminHorariosActivity.class)));

        // Últimas reservas
        LinearLayout espacio = new LinearLayout(this);
        espacio.setPadding(0, Utilidades.dp(this, 14), 0, 0);
        c.addView(espacio);
        Utilidades.tituloSeccion(this, c, getString(R.string.ultimas_reservas), getString(R.string.actividad_reciente));
        ArrayList<Tarjeta> ultimas = new ArrayList<>();
        for (Reserva r : bd.ultimasReservas(6)) {
            Tarjeta t = Tarjetas.reserva(this, r);
            t.titulo = r.cliente;
            t.subtitulo = r.actividad + " · " + Utilidades.nombreDia(this, r.diaSemana) + " " + r.horaInicio;
            t.derecha = "";
            t.fecha = "";
            ultimas.add(t);
        }
        if (ultimas.isEmpty()) Utilidades.vacio(this, c, getString(R.string.sin_reservas_filtros));
        Utilidades.pintarTarjetas(this, c, ultimas, null);
    }

    private LinearLayout grafica(LinearLayout panel) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        panel.addView(g);
        return g;
    }

    /**
     * Devuelve {posiciones, valores} de los "cuantos" valores más altos, de mayor a menor
     */
    static int[][] ordenar(String[] nombres, int[] valores, int cuantos) {
        Integer[] idx = new Integer[valores.length];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        java.util.Arrays.sort(idx, (a, b) -> valores[b] - valores[a]);
        int n = Math.min(cuantos, idx.length);
        int[][] r = new int[2][n];
        for (int i = 0; i < n; i++) {
            r[0][i] = idx[i];
            r[1][i] = valores[idx[i]];
        }
        return r;
    }

    /**
     * Devuelve los nombres que están en esas posiciones (para las etiquetas de las gráficas).
     * @param nombres todos los nombres
     * @param posiciones posiciones que se quieren
     * @return los nombres elegidos
     */
    static String[] nombresDe(String[] nombres, int[] posiciones) {
        String[] r = new String[posiciones.length];
        for (int i = 0; i < r.length; i++) r[i] = nombres[posiciones[i]];
        return r;
    }
}
