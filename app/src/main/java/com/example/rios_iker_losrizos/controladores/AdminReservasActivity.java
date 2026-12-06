package com.example.rios_iker_losrizos.controladores;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Todas las reservas con filtros y cambio de estado (routes/admin.reservas.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class AdminReservasActivity extends ListaActivity {

    private static final String[] ESTADOS = {"confirmada", "asistio", "no_asistio", "cancelada"};
    private ArrayList<Actividad> actividades;
    private ArrayList<Usuario> monitores;
    private ArrayList<Reserva> reservas = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.reservas; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        ver(btnAccion);
        btnAccion.setText(R.string.limpiar_filtros);
        btnAccion.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.marino)));
        btnAccion.setOnClickListener(v -> {
            etBuscar.setText("");
            etFecha.setText("");
            spFiltro1.setSelection(0);
            spFiltro2.setSelection(0);
            spFiltro3.setSelection(0);
            cargar();
        });
        ver(etBuscar);
        etBuscar.setHint(R.string.buscar_cliente_correo);
        Utilidades.alEscribir(etBuscar, this::cargar);

        actividades = bd.listaActividades();
        ArrayList<String> na = new ArrayList<>();
        na.add(getString(R.string.todas_actividades));
        for (Actividad a : actividades) na.add(a.nombre);
        ver(spFiltro1);
        Utilidades.rellenarLista(this, spFiltro1, na);
        Utilidades.alElegir(spFiltro1, this::cargar);

        monitores = bd.listaMonitores("");
        ArrayList<String> nm = new ArrayList<>();
        nm.add(getString(R.string.todos_monitores));
        for (Usuario m : monitores) nm.add(m.nombreCompleto());
        ver(spFiltro2);
        Utilidades.rellenarLista(this, spFiltro2, nm);
        Utilidades.alElegir(spFiltro2, this::cargar);

        ver(spFiltro3);
        Utilidades.rellenarLista(this, spFiltro3, Arrays.asList(getString(R.string.todos_estados),
                getString(R.string.estado_confirmada), getString(R.string.estado_asistio),
                getString(R.string.estado_no_asistio), getString(R.string.estado_cancelada)));
        Utilidades.alElegir(spFiltro3, this::cargar);

        ver(etFecha);
        Formulario.cajaFecha(this, etFecha);
        Utilidades.alEscribir(etFecha, this::cargar);
    }

    @Override
    protected void cargar() {
        int a = spFiltro1.getSelectedItemPosition(), m = spFiltro2.getSelectedItemPosition(), e = spFiltro3.getSelectedItemPosition();
        reservas = bd.listaReservas(etBuscar.getText().toString(), a <= 0 ? 0 : actividades.get(a - 1).id,
                m <= 0 ? 0 : monitores.get(m - 1).idPerfil, e <= 0 ? "" : ESTADOS[e - 1], etFecha.getText().toString());
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_reservas_encontradas, 2, reservas.size(), bd.numero("SELECT COUNT(*) FROM reservas")));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Reserva r : reservas) {
            Tarjeta t = Tarjetas.reserva(this, r);
            t.titulo = r.cliente;
            t.subtitulo = r.actividad + " · " + r.monitor + " · " + r.sala;
            t.fecha = Utilidades.nombreDia(this, r.diaSemana) + " " + Utilidades.fechaCorta(r.fecha);
            t.derecha = r.horaInicio;
            t.accion = r.estado.equals("cancelada") ? "" : getString(R.string.cambiar_estado);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_reservas_filtros));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        Reserva r = null;
        for (Reserva x : reservas) if (x.id == t.id) r = x;
        if (r == null) return;
        if (r.estado.equals("cancelada")) {
            Utilidades.toast(this, getString(R.string.reserva_ya_cancelada));
            return;
        }
        final Reserva res = r;
        String[] textos = {getString(R.string.estado_confirmada), getString(R.string.estado_asistio),
                getString(R.string.estado_no_asistio), getString(R.string.estado_cancelada)};
        new AlertDialog.Builder(this).setTitle(R.string.cambiar_estado)
                .setSingleChoiceItems(textos, Arrays.asList(ESTADOS).indexOf(res.estado), (d, i) -> {
                    d.dismiss();
                    if (ESTADOS[i].equals(res.estado)) return;
                    if (ESTADOS[i].equals("cancelada")) {
                        // Cancelar libera la plaza para la lista de espera
                        Utilidades.confirmar(this, getString(R.string.cancelar_reserva_pregunta),
                                getString(R.string.cancelar_reserva_desc), getString(R.string.cancelar_reserva), () -> {
                                    Utilidades.toast(this, bd.cancelarReserva(res.id, true));
                                    refrescar();
                                });
                    } else {
                        bd.cambiarEstadoReserva(res.id, ESTADOS[i]);
                        Utilidades.toast(this, getString(R.string.ok_reserva_marcada, textos[i]));
                        refrescar();
                    }
                }).show();
    }
}
