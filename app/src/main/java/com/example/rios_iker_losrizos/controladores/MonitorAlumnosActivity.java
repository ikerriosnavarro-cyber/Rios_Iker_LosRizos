package com.example.rios_iker_losrizos.controladores;

import java.util.Locale;
import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.modelo.Reserva;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;
import java.util.LinkedHashMap;

/**
 * Alumnos inscritos en las clases del monitor (routes/monitor.alumnos.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class MonitorAlumnosActivity extends ListaActivity {

    @Override
    protected int titulo() { return R.string.mis_alumnos; }

    @Override
    protected String rol() { return "monitor"; }

    @Override
    protected void preparar() {
        ver(etBuscar);
        etBuscar.setHint(R.string.buscar_alumno);
        Utilidades.alEscribir(etBuscar, this::cargar);
    }

    @Override
    protected void cargar() {
        // Se juntan las reservas de todas sus clases por cliente
        LinkedHashMap<Integer, Tarjeta> alumnos = new LinkedHashMap<>();
        LinkedHashMap<Integer, int[]> cuentas = new LinkedHashMap<>(); // {clases, asistencias}
        for (Clase k : bd.listaClases(0, 0, yo.idPerfil, "")) {
            for (Reserva r : bd.reservasDeClase(k.id)) {
                Tarjeta t = alumnos.get(r.clienteId);
                if (t == null) {
                    Usuario u = bd.buscarCliente(r.clienteId);
                    t = new Tarjeta(r.clienteId, r.cliente);
                    t.avatar = u == null ? "" : Utilidades.iniciales(u.nombre, u.apellidos);
                    t.subtitulo = u == null ? "" : u.email + " · " + u.telefono;
                    alumnos.put(r.clienteId, t);
                    cuentas.put(r.clienteId, new int[2]);
                }
                t.detalle += (t.detalle.isEmpty() ? "" : "\n") + k.actividad + " · " + Utilidades.nombreDia(this, k.diaSemana) + " " + k.horaInicio;
                cuentas.get(r.clienteId)[0]++;
                if (r.estado.equals("asistio")) cuentas.get(r.clienteId)[1]++;
            }
        }
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_alumnos_inscritos, 1, alumnos.size()));
        String b = etBuscar.getText().toString().trim().toLowerCase(Locale.getDefault());
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Integer id : alumnos.keySet()) {
            Tarjeta t = alumnos.get(id);
            if (!(t.titulo + " " + t.subtitulo).toLowerCase(Locale.getDefault()).contains(b)) continue;
            t.etiqueta = Utilidades.plural(this, R.plurals.n_clases, 1, cuentas.get(id)[0]);
            t.tono = "primary";
            t.etiqueta2 = Utilidades.plural(this, R.plurals.n_asistencias, 1, cuentas.get(id)[1]);
            t.tono2 = "ok";
            lista.add(t);
        }
        lista.sort((x, y) -> x.titulo.compareToIgnoreCase(y.titulo));
        mostrar(lista, getString(R.string.sin_alumnos_busqueda));
    }
}
