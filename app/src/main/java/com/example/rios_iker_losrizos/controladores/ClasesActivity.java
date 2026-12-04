package com.example.rios_iker_losrizos.controladores;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Actividad;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Clases disponibles para reservar (routes/cliente.clases.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class ClasesActivity extends ListaActivity {

    private ArrayList<Actividad> actividades;
    private ArrayList<Clase> clases = new ArrayList<>();

    @Override
    protected int titulo() { return R.string.clases; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void preparar() {
        tvTitulo.setText(R.string.clases_disponibles);
        // Filtros: buscar actividad, día y actividad
        ver(etBuscar);
        etBuscar.setHint(R.string.buscar_actividad);
        Utilidades.alEscribir(etBuscar, this::cargar);
        ver(spFiltro1);
        Utilidades.rellenarLista(this, spFiltro1, Utilidades.listaDias(this, getString(R.string.todos_los_dias)));
        Utilidades.alElegir(spFiltro1, this::cargar);
        ver(spFiltro2);
        actividades = bd.listaActividades();
        ArrayList<String> nombres = new ArrayList<>();
        nombres.add(getString(R.string.todas_actividades));
        for (Actividad a : actividades) nombres.add(a.nombre);
        Utilidades.rellenarLista(this, spFiltro2, nombres);
        Utilidades.alElegir(spFiltro2, this::cargar);
    }

    @Override
    protected void cargar() {
        int dia = spFiltro1.getSelectedItemPosition(); // 0 = todos
        int act = spFiltro2.getSelectedItemPosition();
        int actividadId = act <= 0 ? 0 : actividades.get(act - 1).id;
        clases = bd.listaClases(Math.max(0, dia), actividadId, 0, etBuscar.getText().toString());
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.n_clases_semana, 1, clases.size()));

        ArrayList<Tarjeta> lista = new ArrayList<>();
        int cliente = yo.idPerfil;
        for (Clase k : clases) {
            Tarjeta t = Tarjetas.clase(this, k);
            t.foto = Tarjetas.foto(k.imagen);
            t.derecha = k.horaInicio;
            t.detalle = k.descripcion;
            t.fecha = Utilidades.fechaLarga(this, k.fecha);
            // Botón según la situación (como en la web)
            if (bd.tieneReserva(cliente, k.id)) {
                t.accion = getString(R.string.ya_reservada);
                t.etiqueta2 = getString(R.string.reservada);
                t.tono2 = "primary";
            } else if (bd.estaEnEspera(cliente, k.id)) {
                t.accion = getString(R.string.en_lista_espera);
            } else if (Tarjetas.empezada(k.fecha, k.horaInicio)) {
                t.accion = getString(R.string.clase_pasada);
                t.apagada = true;
            } else if (k.completa()) {
                t.accion = getString(R.string.apuntarme_espera);
            } else {
                t.accion = getString(R.string.reservar_mayus);
            }
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_clases_filtros));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        Clase k = null;
        for (Clase x : clases) if (x.id == t.id) k = x;
        if (k == null) return;
        int cliente = yo.idPerfil;
        if (bd.tieneReserva(cliente, k.id)) {
            Utilidades.toast(this, getString(R.string.err_ya_reservada));
        } else if (bd.estaEnEspera(cliente, k.id)) {
            Utilidades.toast(this, getString(R.string.err_ya_en_espera));
        } else if (Tarjetas.empezada(k.fecha, k.horaInicio)) {
            Utilidades.toast(this, getString(R.string.err_clase_pasada));
        } else if (k.completa()) {
            // Clase llena: se apunta a la lista de espera
            String error = bd.apuntarEspera(cliente, k.id);
            Utilidades.toast(this, error != null ? error
                    : getString(R.string.ok_en_espera, bd.posicionEspera(cliente, k.id)));
            refrescar();
        } else {
            confirmarReserva(k);
        }
    }

    /**
     * "¿Quieres reservar esta clase?" con los datos de la clase
     */
    private void confirmarReserva(Clase k) {
        String datos = getString(R.string.dato_actividad, k.actividad) + "\n"
                + getString(R.string.dato_monitor, k.monitor) + "\n"
                + getString(R.string.dato_fecha, Utilidades.fechaLarga(this, k.fecha)) + "\n"
                + getString(R.string.dato_hora, k.horaInicio + " – " + k.horaFin) + "\n"
                + getString(R.string.dato_sala, k.sala) + "\n\n"
                + getString(R.string.revisa_datos);
        Utilidades.confirmar(this, getString(R.string.quieres_reservar), datos, getString(R.string.confirmar_reserva), () -> {
            String error = bd.reservar(yo.idPerfil, k.id);
            Utilidades.toast(this, error != null ? error : getString(R.string.ok_reserva, k.actividad));
            refrescar();
        });
    }
}
