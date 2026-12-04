package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Catálogo de actividades (routes/admin.actividades.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class ActividadesActivity extends ListaActivity {

    // Imágenes que se pueden elegir (fotos de la web)
    private static final String[] IMAGENES = {"spinning", "yoga", "pilates", "crossfit", "zumba", "funcional", "gap", "bodypump", "boxeo", "aquagym"};
    private static final String[] NIVELES = {"Principiante", "Intermedio", "Avanzado"};

    private ArrayList<Actividad> actividades = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.actividades; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        tvTitulo.setText(R.string.actividades_deportivas);
        ver(btnAccion);
        btnAccion.setText(R.string.nueva_actividad_mas);
        btnAccion.setOnClickListener(v -> formulario(null));
    }

    @Override
    protected void cargar() {
        actividades = bd.listaActividades();
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_actividades_catalogo, 1, actividades.size()));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Actividad a : actividades) {
            Tarjeta t = new Tarjeta(a.id, a.nombre);
            t.foto = Actividad.fotoDe(a.imagen);
            t.subtitulo = a.descripcion;
            t.fecha = getString(R.string.min_plazas_nivel, a.duracion, a.capacidadMaxima, nivel(a.nivel));
            boolean activa = a.estado.equals("activo");
            t.etiqueta = getString(activa ? R.string.activa : R.string.inactiva);
            t.tono = activa ? "ok" : "neutro";
            t.accion = getString(R.string.gestionar);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_actividades));
    }

    private String nivel(String n) {
        int i = Arrays.asList(NIVELES).indexOf(n);
        return getResources().getStringArray(R.array.niveles)[Math.max(0, i)];
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        for (Actividad a : actividades) {
            if (a.id != t.id) continue;
            new AlertDialog.Builder(this).setTitle(a.nombre)
                    .setItems(new String[]{getString(R.string.editar), getString(R.string.eliminar)}, (d, i) -> {
                        if (i == 0) formulario(a);
                        else Utilidades.confirmar(this, getString(R.string.eliminar_actividad_pregunta),
                                getString(R.string.eliminar_actividad_desc), getString(R.string.eliminar), () -> {
                                    bd.borrarActividad(a.id);
                                    Utilidades.toast(this, getString(R.string.ok_actividad_eliminada));
                                    refrescar();
                                });
                    }).show();
        }
    }

    private void formulario(Actividad a) {
        boolean nueva = a == null;
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_actividad, null);
        EditText etNombre = v.findViewById(R.id.etNombre), etDescripcion = v.findViewById(R.id.etDescripcion),
                etDuracion = v.findViewById(R.id.etDuracion), etCapacidad = v.findViewById(R.id.etCapacidad);
        Spinner spImagen = v.findViewById(R.id.spImagen), spNivel = v.findViewById(R.id.spNivel), spEstado = v.findViewById(R.id.spEstado);
        Utilidades.rellenarLista(this, spImagen, Arrays.asList(getResources().getStringArray(R.array.imagenes)));
        Utilidades.rellenarLista(this, spNivel, Arrays.asList(getResources().getStringArray(R.array.niveles)));
        Utilidades.rellenarLista(this, spEstado, Arrays.asList(getString(R.string.activa), getString(R.string.inactiva)));
        if (nueva) { // valores iniciales de la web
            etDuracion.setText(String.valueOf(55));
            etCapacidad.setText(String.valueOf(15));
            spNivel.setSelection(1);
            spImagen.setSelection(3);
        } else {
            etNombre.setText(a.nombre);
            etDescripcion.setText(a.descripcion);
            etDuracion.setText(String.valueOf(a.duracion));
            etCapacidad.setText(String.valueOf(a.capacidadMaxima));
            spImagen.setSelection(Math.max(0, Arrays.asList(IMAGENES).indexOf(a.imagen)));
            spNivel.setSelection(Math.max(0, Arrays.asList(NIVELES).indexOf(a.nivel)));
            spEstado.setSelection(a.estado.equals("activo") ? 0 : 1);
        }
        Formulario f = new Formulario()
                .campo(etNombre, v.findViewById(R.id.tvErrNombre), x -> {
                    String e = Validacion.nombre(this, x, false);
                    // No puede haber dos actividades con el mismo nombre
                    if (e == null && bd.numero("SELECT COUNT(*) FROM actividades WHERE lower(nombre) = lower(?) AND id <> ?",
                            x.trim(), String.valueOf(nueva ? 0 : a.id)) > 0) e = getString(R.string.err_actividad_repetida);
                    return e;
                })
                .campo(etDescripcion, v.findViewById(R.id.tvErrDescripcion), x -> Validacion.texto(this, x, 15, R.string.la_descripcion))
                .campo(etDuracion, v.findViewById(R.id.tvErrDuracion), x -> Validacion.numero(this, x, 15, 180))
                .campo(etCapacidad, v.findViewById(R.id.tvErrCapacidad), x -> Validacion.numero(this, x, 1, 60));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(nueva ? R.string.nueva_actividad : R.string.editar_actividad).setView(v)
                .setPositiveButton(R.string.guardar_actividad, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) {
                Utilidades.toast(this, getString(R.string.revisa_campos));
                return;
            }
            Actividad g = nueva ? new Actividad() : a;
            g.nombre = etNombre.getText().toString();
            g.descripcion = etDescripcion.getText().toString();
            g.duracion = Validacion.entero(etDuracion.getText().toString());
            g.capacidadMaxima = Validacion.entero(etCapacidad.getText().toString());
            g.imagen = IMAGENES[spImagen.getSelectedItemPosition()];
            g.nivel = NIVELES[spNivel.getSelectedItemPosition()];
            g.estado = spEstado.getSelectedItemPosition() == 0 ? "activo" : "inactivo";
            bd.guardarActividad(g);
            d.dismiss();
            Utilidades.toast(this, getString(nueva ? R.string.ok_actividad_creada : R.string.ok_actividad_guardada));
            refrescar();
        });
    }
}
