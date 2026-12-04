package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Sala;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Salas del centro (routes/admin.salas.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class SalasActivity extends ListaActivity {

    private ArrayList<Sala> salas = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.salas; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        ver(btnAccion);
        btnAccion.setText(R.string.nueva_sala_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
    }

    @Override
    protected void cargar() {
        salas = bd.listaSalas();
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_espacios, 1, salas.size()));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Sala s : salas) {
            Tarjeta t = new Tarjeta(s.id, s.nombre);
            t.subtitulo = getString(R.string.plazas_ubicacion, s.capacidad, s.ubicacion);
            t.detalle = s.equipamiento;
            t.fecha = Utilidades.plural(this, R.plurals.n_clases_programadas, 1, bd.clasesDeSala(s.id));
            boolean abierta = s.estado.equals("activo");
            t.etiqueta = getString(abierta ? R.string.operativa : R.string.cerrada);
            t.tono = abierta ? "ok" : "neutro";
            t.accion = getString(R.string.gestionar);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_salas));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        for (Sala s : salas) {
            if (s.id != t.id) continue;
            new AlertDialog.Builder(this).setTitle(s.nombre)
                    .setItems(new String[]{getString(R.string.editar), getString(R.string.eliminar)}, (d, i) -> {
                        if (i == 0) formulario(s);
                        else Utilidades.confirmar(this, getString(R.string.eliminar_sala_pregunta),
                                getString(R.string.eliminar_sala_desc), getString(R.string.eliminar), () -> {
                                    bd.borrarSala(s.id);
                                    Utilidades.toast(this, getString(R.string.ok_sala_eliminada));
                                    refrescar();
                                });
                    }).show();
        }
    }

    private void formulario(Sala s) {
        boolean nueva = s == null;
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_sala, null);
        EditText etNombre = v.findViewById(R.id.etNombre), etCapacidad = v.findViewById(R.id.etCapacidad),
                etUbicacion = v.findViewById(R.id.etUbicacion), etEquipamiento = v.findViewById(R.id.etEquipamiento);
        Spinner spEstado = v.findViewById(R.id.spEstado);
        Utilidades.rellenarLista(this, spEstado, Arrays.asList(getString(R.string.operativa), getString(R.string.cerrada)));
        if (nueva) {
            etCapacidad.setText(String.valueOf(20));
            etUbicacion.setText(R.string.planta_baja);
        } else {
            etNombre.setText(s.nombre);
            etCapacidad.setText(String.valueOf(s.capacidad));
            etUbicacion.setText(s.ubicacion);
            etEquipamiento.setText(s.equipamiento);
            spEstado.setSelection(s.estado.equals("activo") ? 0 : 1);
        }
        Formulario f = new Formulario()
                .campo(etNombre, v.findViewById(R.id.tvErrNombre), x -> {
                    String e = Validacion.nombreSala(this, x);
                    // No puede haber dos salas con el mismo nombre
                    if (e == null && bd.numero("SELECT COUNT(*) FROM salas WHERE lower(nombre) = lower(?) AND id <> ?",
                            x.trim(), String.valueOf(nueva ? 0 : s.id)) > 0) e = getString(R.string.err_sala_repetida);
                    return e;
                })
                .campo(etCapacidad, v.findViewById(R.id.tvErrCapacidad), x -> Validacion.numero(this, x, 1, 80))
                .campo(etUbicacion, v.findViewById(R.id.tvErrUbicacion), x -> Validacion.texto(this, x, 3, R.string.la_ubicacion))
                .campo(etEquipamiento, v.findViewById(R.id.tvErrEquipamiento), x -> Validacion.texto(this, x, 5, R.string.el_equipamiento));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(nueva ? R.string.nueva_sala : R.string.editar_sala).setView(v)
                .setPositiveButton(R.string.guardar_sala, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) {
                Utilidades.toast(this, getString(R.string.revisa_campos));
                return;
            }
            Sala g = nueva ? new Sala() : s;
            g.nombre = etNombre.getText().toString();
            g.capacidad = Validacion.entero(etCapacidad.getText().toString());
            g.ubicacion = etUbicacion.getText().toString();
            g.equipamiento = etEquipamiento.getText().toString();
            g.estado = spEstado.getSelectedItemPosition() == 0 ? "activo" : "inactivo";
            bd.guardarSala(g);
            d.dismiss();
            Utilidades.toast(this, getString(nueva ? R.string.ok_sala_creada : R.string.ok_sala_guardada));
            refrescar();
        });
    }
}
