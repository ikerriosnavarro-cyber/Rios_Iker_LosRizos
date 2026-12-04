package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.modelo.Sala;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;

/**
 * Planificación semanal de clases (routes/admin.horarios.tsx).
 * No deja poner al mismo monitor ni la misma sala en dos clases a la vez.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class AdminHorariosActivity extends ListaActivity {

    private ArrayList<Clase> clases = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.horarios; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        tvDescripcion.setText(R.string.horarios_desc);
        ver(spFiltro1);
        Utilidades.rellenarLista(this, spFiltro1, Utilidades.listaDias(this, getString(R.string.todos_los_dias)));
        Utilidades.alElegir(spFiltro1, this::cargar);
        ver(btnAccion);
        btnAccion.setText(R.string.nuevo_horario_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
    }

    @Override
    protected void cargar() {
        clases = bd.listaClases(Math.max(0, spFiltro1.getSelectedItemPosition()), 0, 0, "");
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Clase k : clases) {
            Tarjeta t = Tarjetas.clase(this, k);
            t.titulo = Utilidades.nombreDia(this, k.diaSemana) + " · " + k.actividad;
            t.foto = 0;
            t.fecha = Utilidades.fechaCorta(k.fecha);
            t.accion = getString(R.string.gestionar);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_clases));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        for (Clase k : clases) {
            if (k.id != t.id) continue;
            new AlertDialog.Builder(this).setTitle(t.titulo)
                    .setItems(new String[]{getString(R.string.editar), getString(R.string.eliminar)}, (d, i) -> {
                        if (i == 0) formulario(k);
                        else Utilidades.confirmar(this, getString(R.string.eliminar_clase_pregunta),
                                getString(R.string.eliminar_clase_desc), getString(R.string.eliminar), () -> {
                                    bd.borrarClase(k.id);
                                    Utilidades.toast(this, getString(R.string.ok_horario_eliminado));
                                    refrescar();
                                });
                    }).show();
        }
    }

    private void formulario(Clase k) {
        boolean nueva = k == null;
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_clase, null);
        Spinner spActividad = v.findViewById(R.id.spActividad), spMonitor = v.findViewById(R.id.spMonitor),
                spSala = v.findViewById(R.id.spSala), spDia = v.findViewById(R.id.spDia);
        EditText etHora = v.findViewById(R.id.etHora), etCapacidad = v.findViewById(R.id.etCapacidad);
        Formulario.cajaHora(this, etHora);

        ArrayList<Actividad> actividades = bd.listaActividades();
        ArrayList<Usuario> monitores = bd.listaMonitores("");
        ArrayList<Sala> salas = bd.listaSalas();
        ArrayList<String> na = new ArrayList<>(), nm = new ArrayList<>(), ns = new ArrayList<>();
        for (Actividad a : actividades) na.add(a.nombre);
        for (Usuario m : monitores) nm.add(m.nombreCompleto() + (m.activo() ? "" : " (" + getString(R.string.inactivo) + ")"));
        for (Sala s : salas) ns.add(s.nombre + " · " + Utilidades.plural(this, R.plurals.n_plazas, 1, s.capacidad));
        Utilidades.rellenarLista(this, spActividad, na);
        Utilidades.rellenarLista(this, spMonitor, nm);
        Utilidades.rellenarLista(this, spSala, ns);
        Utilidades.rellenarLista(this, spDia, Utilidades.listaDias(this, null));

        if (nueva) {
            int dia = spFiltro1.getSelectedItemPosition();
            spDia.setSelection(dia > 0 ? dia - 1 : 0);
            etHora.setText(R.string.hora_por_defecto);
            etCapacidad.setText(String.valueOf(15));
        } else {
            for (int i = 0; i < actividades.size(); i++) if (actividades.get(i).id == k.actividadId) spActividad.setSelection(i);
            for (int i = 0; i < monitores.size(); i++) if (monitores.get(i).idPerfil == k.monitorId) spMonitor.setSelection(i);
            for (int i = 0; i < salas.size(); i++) if (salas.get(i).id == k.salaId) spSala.setSelection(i);
            spDia.setSelection(k.diaSemana - 1);
            etHora.setText(k.horaInicio);
            etCapacidad.setText(String.valueOf(k.capacidad));
        }
        Formulario f = new Formulario()
                .campo(etHora, v.findViewById(R.id.tvErrHora), x -> Validacion.hora(this, x))
                .campo(etCapacidad, v.findViewById(R.id.tvErrCapacidad), x -> {
                    // La capacidad no puede superar la de la sala
                    int max = salas.isEmpty() ? 60 : Math.min(60, salas.get(spSala.getSelectedItemPosition()).capacidad);
                    return Validacion.numero(this, x, 1, max);
                });
        AlertDialog d = new AlertDialog.Builder(this).setTitle(nueva ? R.string.nuevo_horario : R.string.editar_horario).setView(v)
                .setPositiveButton(R.string.guardar_horario, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (actividades.isEmpty() || monitores.isEmpty() || salas.isEmpty()) {
                Utilidades.toast(this, getString(R.string.err_faltan_datos_horario));
                return;
            }
            if (!f.validar()) return;
            Clase g = nueva ? new Clase() : k;
            g.actividadId = actividades.get(spActividad.getSelectedItemPosition()).id;
            g.monitorId = monitores.get(spMonitor.getSelectedItemPosition()).idPerfil;
            g.salaId = salas.get(spSala.getSelectedItemPosition()).id;
            g.diaSemana = spDia.getSelectedItemPosition() + 1;
            g.horaInicio = etHora.getText().toString();
            g.capacidad = Validacion.entero(etCapacidad.getText().toString());
            String error = bd.guardarClase(g);
            if (error != null) {
                TextView err = v.findViewById(R.id.tvErrHora);
                err.setText(error);
                err.setVisibility(View.VISIBLE);
                return;
            }
            d.dismiss();
            Utilidades.toast(this, getString(nueva ? R.string.ok_horario_creado : R.string.ok_horario_guardado));
            refrescar();
        });
    }
}
