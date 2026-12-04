package com.example.rios_iker_losrizos.controladores;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.Tarjetas;
import com.example.rios_iker_losrizos.modelo.Clase;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Clases completas en las que el cliente espera plaza (routes/cliente.lista-espera.tsx)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class ListaEsperaActivity extends ListaActivity {

    @Override
    protected int titulo() { return R.string.lista_espera; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void cargar() {
        ArrayList<Clase> clases = bd.clasesEnEspera(yo.idPerfil);
        tvDescripcion.setText(Utilidades.plural(this, R.plurals.apuntado_en_n, 1, clases.size()));
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Clase k : clases) {
            int posicion = bd.posicionEspera(yo.idPerfil, k.id);
            int total = bd.totalEspera(k.id);
            Tarjeta t = Tarjetas.clase(this, k);
            t.derecha = k.horaInicio;
            t.etiqueta = getString(R.string.posicion_n, posicion);
            t.tono = "warn";
            t.detalle = getString(R.string.posicion_de, posicion, total);
            t.accion = getString(R.string.salir_lista);
            lista.add(t);
        }
        mostrar(lista, getString(R.string.sin_espera));
    }

    @Override
    protected void alPulsar(Tarjeta t) {
        Utilidades.confirmar(this, getString(R.string.salir_espera_pregunta), getString(R.string.salir_espera_desc),
                getString(R.string.salir), () -> {
                    bd.salirEspera(yo.idPerfil, t.id);
                    Utilidades.toast(this, getString(R.string.ok_salir_espera));
                    refrescar();
                });
    }
}
