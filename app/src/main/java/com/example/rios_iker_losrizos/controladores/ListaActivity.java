package com.example.rios_iker_losrizos.controladores;

import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.adaptadores.TarjetaAdapter;

import java.util.ArrayList;

/**
 * Pantallas que son una lista de tarjetas con título, filtros y botón (pantalla_lista.xml).
 * Guarda las vistas comunes para no repetir los findViewById en cada pantalla.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public abstract class ListaActivity extends PanelActivity {

    protected TextView tvTitulo, tvDescripcion, tvVacio;
    protected EditText etBuscar, etFecha;
    protected Spinner spFiltro1, spFiltro2, spFiltro3;
    protected Button btnAccion;
    protected RadioGroup rgPestanas;
    protected ListView lvLista;
    protected ArrayList<Tarjeta> tarjetas = new ArrayList<>();

    @Override
    protected int layout() {
        return R.layout.pantalla_lista;
    }

    @Override
    protected void iniciar() {
        tvTitulo = findViewById(R.id.tvTitulo);
        tvDescripcion = findViewById(R.id.tvDescripcion);
        tvVacio = findViewById(R.id.tvVacio);
        etBuscar = findViewById(R.id.etBuscar);
        etFecha = findViewById(R.id.etFecha);
        spFiltro1 = findViewById(R.id.spFiltro1);
        spFiltro2 = findViewById(R.id.spFiltro2);
        spFiltro3 = findViewById(R.id.spFiltro3);
        btnAccion = findViewById(R.id.btnAccion);
        rgPestanas = findViewById(R.id.rgPestanas);
        lvLista = findViewById(R.id.lvLista);
        tvTitulo.setText(titulo());
        lvLista.setOnItemClickListener((parent, view, position, id) -> alPulsar(tarjetas.get(position)));
        preparar();
    }

    /**
     * Aquí cada pantalla enseña sus filtros y botones
     */
    protected void preparar() { }

    /**
     * Qué pasa al pulsar una tarjeta
     */
    protected void alPulsar(Tarjeta t) { }

    /**
     * Pinta las tarjetas o el mensaje de vacío
     */
    protected void mostrar(ArrayList<Tarjeta> lista, String mensajeVacio) {
        tarjetas = lista;
        lvLista.setAdapter(new TarjetaAdapter(this, lista));
        tvVacio.setText(mensajeVacio);
        tvVacio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
        lvLista.setVisibility(lista.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /**
     * Hace visible un elemento de la pantalla (filtros, botón, pestañas).
     * @param v vista que se enseña
     */
    protected void ver(View v) {
        v.setVisibility(View.VISIBLE);
    }
}
