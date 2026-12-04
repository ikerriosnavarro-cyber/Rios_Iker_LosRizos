package com.example.rios_iker_losrizos.controladores;

import android.widget.LinearLayout;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Nutricionistas del centro (routes/admin.nutricionistas.tsx): activar/desactivar, eliminar,
 * asignar un cliente y "Asignar plan a un cliente"
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class AdminNutriActivity extends ListaActivity {

    private ArrayList<Usuario> nutris = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.nutricionistas; }

    @Override
    protected String rol() { return "admin"; }

    @Override
    protected void preparar() {
        ver(btnAccion);
        btnAccion.setText(R.string.asignar_plan);
        btnAccion.setOnClickListener(v -> asignarPlan());
    }

    @Override
    protected void cargar() {
        nutris = bd.listaNutricionistas(false);
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_profesionales, 1, nutris.size()));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Usuario n : nutris) {
            Tarjeta t = new Tarjeta(n.idPerfil, n.nombreCompleto());
            t.avatar = Utilidades.iniciales(n.nombre, n.apellidos);
            t.subtitulo = n.especialidad + " · " + n.colegiado;
            t.detalle = n.email + " · " + n.telefono;
            t.fecha = Utilidades.plural(this, R.plurals.n_clientes_activos, 1, bd.clientesActivosNutri(n.idPerfil));
            t.etiqueta = getString(n.activo() ? R.string.activo : R.string.inactivo);
            t.tono = n.activo() ? "ok" : "neutro";
            t.accion = getString(R.string.gestionar);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_nutris));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        Usuario n = null;
        for (Usuario x : nutris) if (x.idPerfil == t.id) n = x;
        if (n == null) return;
        final Usuario nutri = n;
        String[] opciones = {getString(R.string.asignar_cliente), getString(nutri.activo() ? R.string.desactivar : R.string.activar),
                getString(R.string.eliminar)};
        new AlertDialog.Builder(this).setTitle(nutri.nombreCompleto()).setItems(opciones, (d, i) -> {
            if (i == 0) {
                elegirCliente(nutri);
            } else if (i == 1) {
                bd.alternarEstado(nutri.id);
                Utilidades.toast(this, getString(R.string.ok_estado));
                refrescar();
            } else {
                Utilidades.confirmar(this, getString(R.string.eliminar_nutri_pregunta), getString(R.string.eliminar_nutri_desc),
                        getString(R.string.eliminar), () -> {
                            bd.borrarUsuario(nutri.id);
                            Utilidades.toast(this, getString(R.string.ok_nutri_eliminado));
                            refrescar();
                        });
            }
        }).show();
    }

    /**
     * Vincula directamente un cliente al nutricionista (queda activo)
     */
    private void elegirCliente(Usuario nutri) {
        ArrayList<Usuario> clientes = bd.listaClientes("", "activo");
        String[] nombres = new String[clientes.size()];
        for (int i = 0; i < clientes.size(); i++) nombres[i] = clientes.get(i).nombreCompleto();
        new AlertDialog.Builder(this).setTitle(R.string.asignar_cliente).setItems(nombres, (d, i) -> {
            bd.vincularNutricionista(clientes.get(i).idPerfil, nutri.idPerfil, true);
            Utilidades.toast(this, getString(R.string.ok_cliente_asignado, clientes.get(i).nombreCompleto(), nutri.nombreCompleto()));
            refrescar();
        }).setNegativeButton(R.string.cancelar, null).show();
    }

    /**
     * "Asignar plan a un cliente": el cliente queda vinculado al autor del plan
     */
    private void asignarPlan() {
        ArrayList<Usuario> clientes = bd.listaClientes("", "activo");
        ArrayList<Dieta> dietas = bd.dietasDeNutri(0, true);
        ArrayList<String> nc = new ArrayList<>(), nd = new ArrayList<>();
        nc.add(getString(R.string.selecciona_cliente));
        for (Usuario u : clientes) nc.add(u.nombreCompleto());
        nd.add(getString(R.string.selecciona_plan));
        for (Dieta d : dietas) {
            Usuario autor = bd.buscarNutricionista(d.nutricionistaId);
            nd.add(d.nombre + (autor == null ? "" : " · " + autor.nombreCompleto()));
        }
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        int p = Utilidades.dp(this, 24);
        v.setPadding(p, 0, p, 0);
        Utilidades.texto(this, v, getString(R.string.asignar_plan_desc), 2);
        Spinner spCliente = new Spinner(this), spPlan = new Spinner(this);
        for (Spinner s : new Spinner[]{spCliente, spPlan}) {
            s.setBackgroundResource(R.drawable.bg_lista);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Utilidades.dp(this, 46));
            lp.topMargin = Utilidades.dp(this, 12);
            v.addView(s, lp);
        }
        Utilidades.rellenarLista(this, spCliente, nc);
        Utilidades.rellenarLista(this, spPlan, nd);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.asignar_plan).setView(v)
                .setPositiveButton(R.string.asignar_plan, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            int c = spCliente.getSelectedItemPosition(), pl = spPlan.getSelectedItemPosition();
            if (c == 0 || pl == 0) {
                Utilidades.toast(this, getString(R.string.elige_cliente_plan));
                return;
            }
            Usuario cliente = clientes.get(c - 1);
            Dieta dieta = dietas.get(pl - 1);
            int[] vinculo = bd.vinculoDeCliente(cliente.idPerfil);
            if (vinculo == null || vinculo[1] != dieta.nutricionistaId || vinculo[2] != 1) {
                bd.vincularNutricionista(cliente.idPerfil, dieta.nutricionistaId, true);
            }
            bd.asignarDieta(cliente.idPerfil, dieta.nutricionistaId, dieta.id);
            d.dismiss();
            Utilidades.toast(this, getString(R.string.ok_plan_asignado));
            refrescar();
        });
    }

}
