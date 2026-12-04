package com.example.rios_iker_losrizos.controladores;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Clientes vinculados al nutricionista (ClientesNutricionista en la web):
 * aceptar solicitudes, asignar o cambiar la dieta y ver sus últimas anotaciones
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class NutriClientesActivity extends ListaActivity {

    private ArrayList<String[]> vinculos = new ArrayList<>(); // {vinculoId, clienteId, estado}

    @Override
    protected int titulo() { return R.string.mis_clientes; }

    @Override
    protected String rol() { return "nutricionista"; }

    @Override
    protected void cargar() {
        vinculos = bd.vinculosDeNutri(yo.idPerfil, false);
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_vinculaciones, 1, vinculos.size()));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (String[] v : vinculos) {
            int clienteId = Integer.parseInt(v[1]);
            Usuario u = bd.buscarCliente(clienteId);
            Tarjeta t = new Tarjeta(clienteId, u.nombreCompleto());
            t.avatar = Utilidades.iniciales(u.nombre, u.apellidos);
            t.subtitulo = u.email + " · " + u.telefono
                    + (u.fechaNacimiento.isEmpty() ? "" : " · " + getString(R.string.nac_fecha, Utilidades.fechaCorta(u.fechaNacimiento)));
            boolean activo = v[2].equals("activo");
            t.etiqueta = getString(activo ? R.string.activo : R.string.solicitud_pendiente);
            t.tono = activo ? "ok" : "warn";
            Dieta d = bd.dietaVigente(clienteId);
            StringBuilder det = new StringBuilder(getString(R.string.dieta_vigente)).append(": ")
                    .append(d == null ? getString(R.string.sin_dieta_asignada)
                            : d.nombre + " · " + getString(R.string.desde_fecha, Utilidades.fechaCorta(d.fechaInicio)));
            det.append("\n").append(getString(R.string.ultimas_anotaciones)).append(":");
            ArrayList<String[]> diario = bd.diario(clienteId, 3);
            if (diario.isEmpty()) det.append("\n").append(getString(R.string.sin_anotaciones));
            for (String[] a : diario) {
                det.append("\n• ").append(Utilidades.fechaCorta(a[1])).append(" · ")
                        .append(NutricionActivity.momento(this, a[2])).append(" — ").append(a[3]);
            }
            t.detalle = det.toString();
            t.accion = !activo ? getString(R.string.aceptar) : getString(d == null ? R.string.asignar_dieta : R.string.cambiar_dieta);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_clientes_vinculados));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        String[] v = null;
        for (String[] x : vinculos) if (Integer.parseInt(x[1]) == t.id) v = x;
        if (v == null) return;
        if (!v[2].equals("activo")) {
            int vinculoId = Integer.parseInt(v[0]);
            Utilidades.confirmar(this, getString(R.string.aceptar_cliente), getString(R.string.aceptar_cliente_desc, t.titulo),
                    getString(R.string.aceptar), () -> {
                        bd.aceptarVinculo(vinculoId);
                        bd.notificar(bd.buscarCliente(t.id).id, "Solicitud aceptada",
                                yo.nombreCompleto() + " ha aceptado tu solicitud de seguimiento.", "exito");
                        Utilidades.toast(this, getString(R.string.ok_cliente_aceptado));
                        refrescar();
                    });
            return;
        }
        // Elegir una de sus dietas activas
        ArrayList<Dieta> dietas = bd.dietasDeNutri(yo.idPerfil, true);
        if (dietas.isEmpty()) {
            Utilidades.aviso(this, getString(R.string.asignar_dieta), getString(R.string.crea_dieta_antes));
            return;
        }
        String[] nombres = new String[dietas.size()];
        for (int i = 0; i < dietas.size(); i++) nombres[i] = dietas.get(i).nombre + " · " + dietas.get(i).objetivo;
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.asignar_dieta_a, t.titulo))
                .setItems(nombres, (d, i) -> {
                    bd.asignarDieta(t.id, yo.idPerfil, dietas.get(i).id);
                    Utilidades.toast(this, getString(R.string.ok_dieta_asignada));
                    refrescar();
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }
}
