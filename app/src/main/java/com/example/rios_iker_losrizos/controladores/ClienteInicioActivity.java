package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Recompensa;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Inicio del cliente (routes/cliente.index.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class ClienteInicioActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.inicio; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void cargar() {
        bd.otorgarPuntos(); // suma los puntos de las clases que ya han terminado
        LinearLayout c = contenido();
        int cliente = yo.idPerfil;

        // --- Tarjeta de puntos ---
        int puntos = bd.saldo(cliente);
        Recompensa siguiente = null;
        for (Recompensa r : bd.listaRecompensas(true)) {
            if (r.puntos > puntos) {
                siguiente = r;
                break;
            }
        }
        View tp = LayoutInflater.from(this).inflate(R.layout.tarjeta_puntos, c, false);
        ((TextView) tp.findViewById(R.id.tvPuntos)).setText(Utilidades.plural(this, R.plurals.n_puntos, 1, puntos));
        ((TextView) tp.findViewById(R.id.tvSiguiente)).setText(siguiente == null ? getString(R.string.todos_premios)
                : Utilidades.plural(this, R.plurals.siguiente_premio_faltan, 2, siguiente.nombre, siguiente.puntos - puntos));
        ((TextView) tp.findViewById(R.id.tvIrPremios)).setText(R.string.premios_flecha);
        tp.setOnClickListener(v -> startActivity(new Intent(this, PremiosActivity.class)));
        c.addView(tp);

        // --- Datos de las reservas ---
        ArrayList<Reserva> todas = bd.reservasDeCliente(cliente);
        ArrayList<Reserva> proximas = new ArrayList<>();
        int activas = 0, deHoy = 0, esteMes = 0;
        String hoy = Utilidades.hoy();
        HashMap<String, Integer> veces = new HashMap<>();
        for (Reserva r : todas) {
            if (r.estado.equals("confirmada")) {
                activas++;
                if (r.fecha.equals(hoy)) deHoy++;
                if (!Tarjetas.empezada(r.fecha, r.horaInicio)) proximas.add(r);
            }
            if (r.creadaEn.startsWith(hoy.substring(0, 7))) esteMes++;
            Integer n = veces.get(r.actividad);
            veces.put(r.actividad, n == null ? 1 : n + 1);
        }
        // ordenadas por fecha y hora
        proximas.sort((a, b) -> (a.fecha + a.horaInicio).compareTo(b.fecha + b.horaInicio));
        String favorita = "—";
        int maxVeces = 0;
        for (String act : veces.keySet()) {
            if (veces.get(act) > maxVeces) {
                maxVeces = veces.get(act);
                favorita = act;
            }
        }

        // --- Saludo ---
        LinearLayout saludo = Utilidades.panel(this, c);
        Utilidades.texto(this, saludo, getString(R.string.hola_nombre, yo.nombre), 1);
        Utilidades.texto(this, saludo, Utilidades.plural(this, R.plurals.cliente_saludo, 2, yo.nombreCompleto(), activas), 2);

        // --- Estadísticas ---
        Reserva proxima = proximas.isEmpty() ? null : proximas.get(0);
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.proxima_reserva),
                        proxima == null ? "—" : Utilidades.diaCorto(this, proxima.diaSemana) + " " + proxima.horaInicio,
                        proxima == null ? getString(R.string.sin_reservas_proximas) : proxima.actividad + " · " + proxima.sala, ""},
                {getString(R.string.reservas_hoy), String.valueOf(deHoy), "", ""},
                {getString(R.string.reservas_este_mes), String.valueOf(esteMes), "", ""},
                {getString(R.string.actividad_favorita), favorita,
                        maxVeces == 0 ? getString(R.string.aun_sin_datos) : Utilidades.plural(this, R.plurals.n_reservas, 1, maxVeces), ""},
        });

        // --- Tu próxima reserva ---
        if (proxima != null) {
            LinearLayout p = Utilidades.panel(this, c);
            p.setBackgroundResource(R.drawable.bg_puntos);
            TextView et = Utilidades.texto(this, p, getString(R.string.tu_proxima_reserva), 2);
            et.setAllCaps(true);
            et.setTypeface(android.graphics.Typeface.MONOSPACE);
            Utilidades.texto(this, p, proxima.actividad, 1);
            Utilidades.texto(this, p, Utilidades.fechaLarga(this, proxima.fecha) + " · " + proxima.horaInicio + " – " + proxima.horaFin, 2);
            Utilidades.texto(this, p, getString(R.string.monitor_dos_puntos, proxima.monitor), 0);
            Utilidades.texto(this, p, getString(R.string.sala_dos_puntos, proxima.sala), 0);
            Utilidades.boton(this, p, getString(R.string.ver_mis_reservas), R.layout.boton,
                    v -> startActivity(new Intent(this, MisReservasActivity.class)));
        }

        // --- Accesos directos ---
        int[][] accesos = {
                {R.drawable.ic_calendario, R.string.reservar_clase},
                {R.drawable.ic_lista, R.string.mis_reservas},
                {R.drawable.ic_horario, R.string.horarios},
                {R.drawable.ic_persona, R.string.mi_perfil},
        };
        Class<?>[] destinos = {ClasesActivity.class, MisReservasActivity.class, HorariosActivity.class, PerfilActivity.class};
        LinearLayout fila = null;
        for (int i = 0; i < accesos.length; i++) {
            if (i % 2 == 0) {
                fila = new LinearLayout(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.bottomMargin = Utilidades.dp(this, 10);
                c.addView(fila, lp);
            }
            View a = LayoutInflater.from(this).inflate(R.layout.acceso, fila, false);
            ((ImageView) a.findViewById(R.id.ivAcceso)).setImageResource(accesos[i][0]);
            ((TextView) a.findViewById(R.id.tvAcceso)).setText(accesos[i][1]);
            Class<?> destino = destinos[i];
            a.setOnClickListener(v -> startActivity(new Intent(this, destino)));
            if (i % 2 == 0) ((LinearLayout.LayoutParams) a.getLayoutParams()).setMarginEnd(Utilidades.dp(this, 10));
            fila.addView(a);
        }

        // --- Mis próximas clases ---
        Utilidades.tituloSeccion(this, c, getString(R.string.mis_proximas_clases), getString(R.string.reservas_confirmadas));
        if (proximas.isEmpty()) {
            Utilidades.vacio(this, c, getString(R.string.sin_reservas_primera));
        } else {
            ArrayList<Tarjeta> lista = new ArrayList<>();
            for (int i = 0; i < Math.min(6, proximas.size()); i++) lista.add(Tarjetas.reserva(this, proximas.get(i)));
            Utilidades.pintarTarjetas(this, c, lista, null);
        }
        Utilidades.boton(this, c, getString(R.string.reservar_clase), R.layout.boton,
                v -> startActivity(new Intent(this, ClasesActivity.class)));
    }
}
