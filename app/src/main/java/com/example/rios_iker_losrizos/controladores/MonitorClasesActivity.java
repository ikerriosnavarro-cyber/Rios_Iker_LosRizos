package com.example.rios_iker_losrizos.controladores;

import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Clases del monitor con la lista de alumnos y su asistencia (routes/monitor.clases.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class MonitorClasesActivity extends ListaActivity {

    private ArrayList<Clase> clases = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.mis_clases; }

    @Override
    protected String rol() { return "monitor"; }

    @Override
    protected void preparar() {
        ver(spFiltro1);
        Utilidades.rellenarLista(this, spFiltro1, Utilidades.listaDias(this, getString(R.string.todos_los_dias)));
        Utilidades.alElegir(spFiltro1, this::cargar);
    }

    @Override
    protected void cargar() {
        int total = bd.numero("SELECT COUNT(*) FROM clases WHERE monitor_id = ?", String.valueOf(yo.idPerfil));
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_clases_asignadas, 1, total));
        clases = bd.listaClases(Math.max(0, spFiltro1.getSelectedItemPosition()), 0, yo.idPerfil, "");
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Clase k : clases) {
            Tarjeta t = Tarjetas.clase(this, k);
            t.subtitulo = Utilidades.nombreDia(this, k.diaSemana) + " " + Utilidades.fechaCorta(k.fecha) + " · " + k.sala;
            t.fecha = "";
            t.etiqueta = getString(R.string.n_alumnos_de, k.ocupadas, k.capacidad);
            t.tono = k.completa() ? "bad" : "ok";
            t.accion = getString(R.string.ver_alumnos);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_clases_monitor));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        for (Clase k : clases) if (k.id == t.id) verAlumnos(k);
    }

    /**
     * Ventana con los alumnos de la clase y los botones Presente / Ausente
     */
    private void verAlumnos(Clase k) {
        ScrollView sv = new ScrollView(this);
        LinearLayout lista = new LinearLayout(this);
        lista.setOrientation(LinearLayout.VERTICAL);
        int p = Utilidades.dp(this, 20);
        lista.setPadding(p, 0, p, Utilidades.dp(this, 8));
        sv.addView(lista);
        Utilidades.texto(this, lista, Utilidades.nombreDia(this, k.diaSemana) + " " + k.horaInicio + " · " + k.sala
                + " · " + getString(R.string.n_alumnos, k.ocupadas, k.capacidad), 2);
        ArrayList<Reserva> alumnos = bd.reservasDeClase(k.id);
        if (alumnos.isEmpty()) Utilidades.vacio(this, lista, getString(R.string.sin_alumnos_clase));
        for (Reserva r : alumnos) {
            View fila = LayoutInflater.from(this).inflate(R.layout.fila_alumno, lista, false);
            Usuario u = bd.buscarCliente(r.clienteId);
            ((TextView) fila.findViewById(R.id.tvAlumno)).setText(r.cliente);
            ((TextView) fila.findViewById(R.id.tvTelefonoAlumno)).setText(u == null ? "" : u.telefono);
            Button presente = fila.findViewById(R.id.btnPresente);
            Button ausente = fila.findViewById(R.id.btnAusente);
            pintarAsistencia(presente, ausente, r.estado);
            presente.setOnClickListener(v -> {
                bd.cambiarEstadoReserva(r.id, "asistio");
                r.estado = "asistio";
                pintarAsistencia(presente, ausente, r.estado);
                Utilidades.toast(this, getString(R.string.ok_presente, u == null ? r.cliente : u.nombre));
            });
            ausente.setOnClickListener(v -> {
                bd.cambiarEstadoReserva(r.id, "no_asistio");
                r.estado = "no_asistio";
                pintarAsistencia(presente, ausente, r.estado);
                Utilidades.toast(this, getString(R.string.ok_ausente, u == null ? r.cliente : u.nombre));
            });
            lista.addView(fila);
        }
        new AlertDialog.Builder(this).setTitle(k.actividad).setView(sv)
                .setPositiveButton(R.string.cerrar, null)
                .setOnDismissListener(d -> refrescar())
                .show();
    }

    /**
     * Presente en naranja y Ausente en rojo cuando están marcados (como en la web)
     */
    private void pintarAsistencia(Button presente, Button ausente, String estado) {
        boolean si = estado.equals("asistio"), no = estado.equals("no_asistio");
        presente.setBackgroundTintList(ColorStateList.valueOf(getColor(si ? R.color.naranja : R.color.tarjeta)));
        presente.setTextColor(getColor(si ? R.color.white : R.color.marino));
        ausente.setBackgroundTintList(ColorStateList.valueOf(getColor(no ? R.color.rojo_suave : R.color.tarjeta)));
        ausente.setTextColor(getColor(no ? R.color.rojo : R.color.marino));
    }
}
