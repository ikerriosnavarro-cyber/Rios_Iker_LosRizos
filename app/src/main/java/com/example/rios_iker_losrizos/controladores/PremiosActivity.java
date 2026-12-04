package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Recompensa;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Puntos y premios del cliente (routes/cliente.premios.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class PremiosActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.premios; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void cargar() {
        bd.otorgarPuntos();
        LinearLayout c = contenido();
        int cliente = yo.idPerfil;
        int puntos = bd.saldo(cliente);
        ArrayList<Recompensa> recompensas = bd.listaRecompensas(true);
        Recompensa siguiente = null;
        for (Recompensa r : recompensas) {
            if (r.puntos > puntos) {
                siguiente = r;
                break;
            }
        }

        // --- Tus puntos ---
        View tp = LayoutInflater.from(this).inflate(R.layout.tarjeta_puntos, c, false);
        ((TextView) tp.findViewById(R.id.tvPuntos)).setText(Utilidades.plural(this, R.plurals.n_puntos, 1, puntos));
        ((TextView) tp.findViewById(R.id.tvSiguiente)).setText(R.string.explicacion_puntos);
        ((TextView) tp.findViewById(R.id.tvIrPremios)).setText(R.string.tus_puntos);
        c.addView(tp);
        LinearLayout p = Utilidades.panel(this, c);
        if (siguiente != null) {
            Utilidades.texto(this, p, getString(R.string.siguiente_premio_dos_puntos, siguiente.nombre), 0);
            Utilidades.texto(this, p, Utilidades.plural(this, R.plurals.te_faltan_n, 1, siguiente.puntos - puntos), 2);
            ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            pb.setMax(100);
            pb.setProgress(Math.min(100, puntos * 100 / siguiente.puntos));
            Utilidades.colorBarra(pb, this, R.color.naranja);
            p.addView(pb, new LinearLayout.LayoutParams(-1, Utilidades.dp(this, 10)));
        } else {
            Utilidades.texto(this, p, getString(R.string.todos_premios), 0);
        }

        // --- Recompensas ---
        Utilidades.tituloSeccion(this, c, getString(R.string.recompensas), "");
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Recompensa r : recompensas) {
            Tarjeta t = new Tarjeta(r.id, r.nombre);
            t.subtitulo = r.descripcion;
            t.derecha = Utilidades.plural(this, R.plurals.n_puntos, 1, r.puntos);
            boolean alcanza = puntos >= r.puntos;
            t.accion = alcanza ? getString(R.string.canjear) : Utilidades.plural(this, R.plurals.te_faltan_n, 1, r.puntos - puntos);
            t.etiqueta = alcanza ? getString(R.string.disponible) : "";
            t.tono = "ok";
            t.apagada = !alcanza;
            lista.add(t);
        }
        Utilidades.pintarTarjetas(this, c, lista, pos -> canjear(recompensas.get(pos), puntos));

        // --- Mis canjes ---
        Utilidades.tituloSeccion(this, c, getString(R.string.mis_canjes), getString(R.string.ensena_codigo));
        ArrayList<String[]> canjes = bd.canjes(cliente, "");
        if (canjes.isEmpty()) Utilidades.vacio(this, c, getString(R.string.sin_canjes));
        ArrayList<Tarjeta> tc = new ArrayList<>();
        for (String[] k : canjes) {
            Tarjeta t = new Tarjeta(Integer.parseInt(k[0]), k[1]);
            t.subtitulo = k[2] + " · " + Utilidades.fechaCorta(k[4]);
            boolean entregado = k[5].equals("entregado");
            t.etiqueta = getString(entregado ? R.string.entregado : R.string.pendiente);
            t.tono = entregado ? "ok" : "warn";
            tc.add(t);
        }
        Utilidades.pintarTarjetas(this, c, tc, null);

        // --- Historial de puntos ---
        Utilidades.tituloSeccion(this, c, getString(R.string.historial), "");
        ArrayList<String[]> movimientos = bd.movimientos(cliente);
        if (movimientos.isEmpty()) {
            Utilidades.vacio(this, c, getString(R.string.sin_puntos));
        } else {
            LinearLayout h = Utilidades.panel(this, c);
            for (String[] m : movimientos) {
                LinearLayout fila = new LinearLayout(this);
                fila.setPadding(0, Utilidades.dp(this, 6), 0, Utilidades.dp(this, 6));
                h.addView(fila);
                LinearLayout izq = new LinearLayout(this);
                izq.setOrientation(LinearLayout.VERTICAL);
                fila.addView(izq, new LinearLayout.LayoutParams(0, -2, 1));
                String motivo = m[0] == null || m[0].isEmpty()
                        ? getString(m[3].equals("1") ? R.string.premio_canjeado : R.string.clase_completada) : m[0];
                Utilidades.texto(this, izq, motivo, 0);
                Utilidades.texto(this, izq, Utilidades.fechaCorta(m[1]), 2);
                int n = Integer.parseInt(m[2]);
                TextView tv = Utilidades.texto(this, fila, (n > 0 ? "+" : "") + n, 0);
                tv.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
                tv.setTextColor(getColor(n > 0 ? R.color.verde : R.color.rojo));
            }
        }
    }

    private void canjear(Recompensa r, int puntos) {
        if (puntos < r.puntos) {
            Utilidades.toast(this, Utilidades.plural(this, R.plurals.te_faltan_n, 1, r.puntos - puntos));
            return;
        }
        Utilidades.confirmar(this, getString(R.string.canjear_pregunta), Utilidades.plural(this, R.plurals.canjear_desc, 2, r.nombre, r.puntos),
                getString(R.string.canjear), () -> {
                    String codigo = bd.canjear(yo.idPerfil, r);
                    if (codigo == null) {
                        Utilidades.toast(this, getString(R.string.err_sin_puntos));
                    } else {
                        Utilidades.aviso(this, getString(R.string.premio_canjeado), getString(R.string.ok_canje, codigo));
                    }
                    refrescar();
                });
    }
}
