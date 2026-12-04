package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;

/**
 * Dietas del nutricionista: crear, editar, activar/archivar y abrir sus comidas (DietasNutricionista en la web)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class DietasActivity extends ListaActivity {

    private ArrayList<Dieta> dietas = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.dietas; }

    @Override
    protected String rol() { return "nutricionista"; }

    @Override
    protected void preparar() {
        tvDescripcion.setText(R.string.dietas_desc);
        ver(btnAccion);
        btnAccion.setText(R.string.nueva_dieta_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
    }

    @Override
    protected void cargar() {
        dietas = bd.dietasDeNutri(yo.idPerfil, false);
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Dieta d : dietas) {
            Tarjeta t = new Tarjeta(d.id, d.nombre);
            t.subtitulo = d.objetivo;
            t.detalle = d.observaciones;
            int comidas = bd.comidasDeDieta(d.id).size();
            int clientes = bd.numero("SELECT COUNT(*) FROM asignaciones_dieta WHERE dieta_id = ? AND estado = 'vigente'", String.valueOf(d.id));
            t.fecha = getString(R.string.dos_datos, Utilidades.plural(this, R.plurals.n_comidas, 1, comidas),
                    Utilidades.plural(this, R.plurals.n_clientes, 1, clientes));
            boolean activa = d.estado.equals("activa");
            t.etiqueta = getString(activa ? R.string.activa : R.string.archivada);
            t.tono = activa ? "ok" : "neutro";
            t.accion = getString(R.string.ver_comidas);
            t.apagada = !activa;
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_dietas));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        Dieta d = null;
        for (Dieta x : dietas) if (x.id == t.id) d = x;
        if (d == null) return;
        final Dieta dieta = d;
        String[] opciones = {getString(R.string.ver_comidas), getString(R.string.editar_dieta),
                getString(dieta.estado.equals("activa") ? R.string.archivar : R.string.activar)};
        new AlertDialog.Builder(this).setTitle(dieta.nombre).setItems(opciones, (x, i) -> {
            if (i == 0) {
                startActivity(new Intent(this, DietaActivity.class).putExtra("dieta", dieta.id));
            } else if (i == 1) {
                formulario(dieta);
            } else {
                dieta.estado = dieta.estado.equals("activa") ? "archivada" : "activa";
                bd.guardarDieta(dieta);
                Utilidades.toast(this, getString(R.string.ok_estado));
                refrescar();
            }
        }).show();
    }

    /**
     * Nueva dieta (d == null) o editar
     */
    private void formulario(Dieta d) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_dieta, null);
        EditText etNombre = v.findViewById(R.id.etNombre);
        EditText etObjetivo = v.findViewById(R.id.etObjetivo);
        EditText etObservaciones = v.findViewById(R.id.etObservaciones);
        if (d != null) {
            etNombre.setText(d.nombre);
            etObjetivo.setText(d.objetivo);
            etObservaciones.setText(d.observaciones);
        }
        Formulario f = new Formulario()
                .campo(etNombre, v.findViewById(R.id.tvErrNombre), x -> Validacion.texto(this, x, 3, R.string.el_nombre))
                .campo(etObjetivo, v.findViewById(R.id.tvErrObjetivo), x -> Validacion.texto(this, x, 3, R.string.el_objetivo));
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle(d == null ? R.string.nueva_dieta : R.string.editar_dieta).setView(v)
                .setPositiveButton(d == null ? R.string.crear_dieta : R.string.guardar, null)
                .setNegativeButton(R.string.cancelar, null).create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) return;
            Dieta nueva = d != null ? d : new Dieta();
            if (d == null) {
                nueva.nutricionistaId = yo.idPerfil;
                nueva.estado = "activa";
            }
            nueva.nombre = etNombre.getText().toString();
            nueva.objetivo = etObjetivo.getText().toString();
            nueva.observaciones = etObservaciones.getText().toString();
            bd.guardarDieta(nueva);
            dlg.dismiss();
            Utilidades.toast(this, getString(d == null ? R.string.ok_dieta_creada : R.string.ok_dieta_guardada));
            refrescar();
        });
    }
}
