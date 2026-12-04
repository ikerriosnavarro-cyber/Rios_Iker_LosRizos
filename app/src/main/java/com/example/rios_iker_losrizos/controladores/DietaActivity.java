package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Comida;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;

/**
 * Comidas de una dieta por día y momento: añadir, editar y quitar
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class DietaActivity extends ListaActivity {

    private Dieta dieta;
    private ArrayList<Comida> comidas = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.dietas; }

    @Override
    protected String rol() { return "nutricionista"; }

    @Override
    protected void preparar() {
        dieta = bd.buscarDieta(getIntent().getIntExtra("dieta", 0));
        // Solo puede ver sus propias dietas
        if (dieta == null || dieta.nutricionistaId != yo.idPerfil) {
            finish();
            return;
        }
        tvTitulo.setText(dieta.nombre);
        ver(btnAccion);
        btnAccion.setText(R.string.anadir_comida_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
        ver(spFiltro1);
        Utilidades.rellenarLista(this, spFiltro1, Utilidades.listaDias(this, getString(R.string.todos_los_dias)));
        Utilidades.alElegir(spFiltro1, this::cargar);
    }

    @Override
    protected void cargar() {
        if (dieta == null) return;
        int dia = spFiltro1.getSelectedItemPosition();
        comidas = bd.comidasDeDieta(dieta.id);
        tvDescripcion.setText(getString(R.string.dos_datos, dieta.objetivo, Utilidades.plural(this, R.plurals.n_comidas, 1, comidas.size())));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Comida k : comidas) {
            if (dia > 0 && k.diaSemana != dia) continue;
            Tarjeta t = new Tarjeta(k.id, Utilidades.nombreDia(this, k.diaSemana) + " · " + NutricionActivity.momento(this, k.momento));
            t.subtitulo = k.alimentos;
            t.detalle = k.cantidades;
            t.fecha = k.indicaciones;
            t.accion = getString(R.string.editar);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_comidas));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        for (Comida k : comidas) {
            if (k.id != t.id) continue;
            new AlertDialog.Builder(this).setTitle(t.titulo)
                    .setItems(new String[]{getString(R.string.editar), getString(R.string.eliminar)}, (d, i) -> {
                        if (i == 0) formulario(k);
                        else Utilidades.confirmar(this, getString(R.string.eliminar_comida), getString(R.string.no_deshacer),
                                getString(R.string.eliminar), () -> {
                                    bd.borrarComida(k.id);
                                    Utilidades.toast(this, getString(R.string.ok_comida_eliminada));
                                    refrescar();
                                });
                    }).show();
        }
    }

    private void formulario(Comida k) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_comida, null);
        Spinner spDia = v.findViewById(R.id.spDia);
        Spinner spMomento = v.findViewById(R.id.spMomento);
        EditText etAlimentos = v.findViewById(R.id.etAlimentos);
        EditText etCantidades = v.findViewById(R.id.etCantidades);
        EditText etIndicaciones = v.findViewById(R.id.etIndicaciones);
        Utilidades.rellenarLista(this, spDia, Utilidades.listaDias(this, null));
        // En la dieta no existe el momento "Otro"
        ArrayList<String> momentos = NutricionActivity.momentosTraducidos(this);
        momentos.remove(momentos.size() - 1);
        Utilidades.rellenarLista(this, spMomento, momentos);
        if (k != null) {
            spDia.setSelection(k.diaSemana - 1);
            for (int i = 0; i < 5; i++) if (NutricionActivity.MOMENTOS[i].equals(k.momento)) spMomento.setSelection(i);
            etAlimentos.setText(k.alimentos);
            etCantidades.setText(k.cantidades);
            etIndicaciones.setText(k.indicaciones);
        } else {
            spDia.setSelection(Math.max(0, spFiltro1.getSelectedItemPosition() - 1));
            spMomento.setSelection(2);
        }
        Formulario f = new Formulario()
                .campo(etAlimentos, v.findViewById(R.id.tvErrAlimentos), x -> Validacion.texto(this, x, 2, R.string.los_alimentos));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(k == null ? R.string.anadir_comida : R.string.editar_comida).setView(v)
                .setPositiveButton(R.string.guardar, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) return;
            Comida c = k != null ? k : new Comida();
            c.dietaId = dieta.id;
            c.diaSemana = spDia.getSelectedItemPosition() + 1;
            c.momento = NutricionActivity.MOMENTOS[spMomento.getSelectedItemPosition()];
            c.alimentos = etAlimentos.getText().toString();
            c.cantidades = etCantidades.getText().toString();
            c.indicaciones = etIndicaciones.getText().toString();
            bd.guardarComida(c);
            d.dismiss();
            Utilidades.toast(this, getString(k == null ? R.string.ok_comida_anadida : R.string.ok_comida_guardada));
            refrescar();
        });
    }
}
