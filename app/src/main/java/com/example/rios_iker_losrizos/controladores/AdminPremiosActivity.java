package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Recompensa;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;

/**
 * Recompensas y canjes de los clientes (routes/admin.premios.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class AdminPremiosActivity extends ListaActivity {

    private int pestana = 0; // 0 = recompensas, 1 = canjes
    private ArrayList<Recompensa> recompensas = new ArrayList<>();
    private ArrayList<String[]> canjes = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.premios; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        btnAccion.setText(R.string.nueva_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
        etBuscar.setHint(R.string.buscar_codigo);
        Utilidades.alEscribir(etBuscar, this::cargar);
        Utilidades.pestanas(this, rgPestanas, new String[]{getString(R.string.recompensas), getString(R.string.canjes)}, 0, p -> {
            pestana = p;
            cargar();
        });
    }

    @Override
    protected void cargar() {
        btnAccion.setVisibility(pestana == 0 ? View.VISIBLE : View.GONE);
        etBuscar.setVisibility(pestana == 1 ? View.VISIBLE : View.GONE);
        ArrayList<Tarjeta> lista = new ArrayList<>();
        if (pestana == 0) {
            tvTitulo.setText(R.string.recompensas);
            recompensas = bd.listaRecompensas(false);
            tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_recompensas, 1, recompensas.size()));
            for (Recompensa r : recompensas) {
                Tarjeta t = new Tarjeta(r.id, r.nombre);
                t.subtitulo = r.descripcion;
                t.derecha = Utilidades.plural(this, R.plurals.n_puntos, 1, r.puntos);
                t.etiqueta = getString(r.activa ? R.string.activa : R.string.inactiva);
                t.tono = r.activa ? "ok" : "neutro";
                t.accion = getString(R.string.gestionar);
                t.apagada = !r.activa;
                lista.add(t);
            }
            mostrar(lista, getString(R.string.sin_recompensas));
        } else {
            tvTitulo.setText(R.string.canjes);
            canjes = bd.canjes(0, etBuscar.getText().toString());
            int pendientes = 0;
            for (String[] k : canjes) {
                Tarjeta t = new Tarjeta(Integer.parseInt(k[0]), k[1]);
                t.subtitulo = k[3] + " · " + k[2];
                t.derecha = Utilidades.fechaCorta(k[4]);
                boolean entregado = k[5].equals("entregado");
                if (!entregado) pendientes++;
                t.etiqueta = getString(entregado ? R.string.entregado : R.string.pendiente);
                t.tono = entregado ? "ok" : "warn";
                t.accion = entregado ? "" : getString(R.string.marcar_entregado);
                lista.add(t);
            }
            tvDescripcion.setText(getString(R.string.dos_datos, Utilidades.plural(this, R.plurals.n_canjes, 1, canjes.size()),
                    Utilidades.plural(this, R.plurals.n_pendientes, 1, pendientes)));
            mostrar(lista, getString(R.string.sin_canjes_admin));
        }
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        if (pestana == 1) {
            for (String[] k : canjes) {
                if (Integer.parseInt(k[0]) != t.id || k[5].equals("entregado")) continue;
                Utilidades.confirmar(this, getString(R.string.marcar_entregado), getString(R.string.entregar_desc, k[1], k[3]),
                        getString(R.string.marcar_entregado), () -> {
                            bd.marcarEntregado(t.id);
                            Utilidades.toast(this, getString(R.string.ok_entregado));
                            refrescar();
                        });
            }
            return;
        }
        for (Recompensa r : recompensas) {
            if (r.id != t.id) continue;
            new AlertDialog.Builder(this).setTitle(r.nombre)
                    .setItems(new String[]{getString(R.string.editar), getString(r.activa ? R.string.desactivar : R.string.activar)}, (d, i) -> {
                        if (i == 0) {
                            formulario(r);
                        } else {
                            r.activa = !r.activa;
                            bd.guardarRecompensa(r);
                            Utilidades.toast(this, getString(R.string.ok_estado));
                            refrescar();
                        }
                    }).show();
        }
    }

    private void formulario(Recompensa r) {
        boolean nueva = r == null;
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_recompensa, null);
        EditText etNombre = v.findViewById(R.id.etNombre), etPuntos = v.findViewById(R.id.etPuntos),
                etDescripcion = v.findViewById(R.id.etDescripcion);
        CheckBox cbActiva = v.findViewById(R.id.cbActiva);
        if (nueva) {
            etPuntos.setText(String.valueOf(500));
            cbActiva.setChecked(true);
        } else {
            etNombre.setText(r.nombre);
            etPuntos.setText(String.valueOf(r.puntos));
            etDescripcion.setText(r.descripcion);
            cbActiva.setChecked(r.activa);
        }
        Formulario f = new Formulario()
                .campo(etNombre, v.findViewById(R.id.tvErrNombre), x -> Validacion.texto(this, x, 3, R.string.el_nombre))
                .campo(etPuntos, v.findViewById(R.id.tvErrPuntos), x -> Validacion.numero(this, x, 1, 100000))
                .campo(etDescripcion, v.findViewById(R.id.tvErrDescripcion), x -> Validacion.texto(this, x, 5, R.string.la_descripcion));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(nueva ? R.string.nueva_recompensa : R.string.editar_recompensa).setView(v)
                .setPositiveButton(R.string.guardar, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) return;
            Recompensa g = nueva ? new Recompensa() : r;
            g.nombre = etNombre.getText().toString();
            g.puntos = Validacion.entero(etPuntos.getText().toString());
            g.descripcion = etDescripcion.getText().toString();
            g.activa = cbActiva.isChecked();
            bd.guardarRecompensa(g);
            d.dismiss();
            Utilidades.toast(this, getString(R.string.ok_recompensa));
            refrescar();
        });
    }
}
