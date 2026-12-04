package com.example.rios_iker_losrizos.controladores;

import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.bbdd.Consultas;
import com.example.rios_iker_losrizos.bbdd.Sincronizacion;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

/**
 * Clase madre de todas las pantallas de los paneles (lo que en la web hacía AppShell):
 * comprueba la sesión y el rol, pone la cabecera y el menú lateral y vuelve a cargar
 * los datos cada vez que la pantalla aparece (onResume).
 * Cada pantalla solo tiene que decir su layout, su título, su rol y qué datos carga.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public abstract class PanelActivity extends AppCompatActivity {

    protected Consultas bd;
    /** el usuario logado */
    protected Usuario yo;
    private boolean lista = false;

    /**
     * Diseño XML de la pantalla.
     * @return id del layout (R.layout...)
     */
    protected abstract int layout();

    /**
     * Título de la cabecera.
     * @return id del texto (R.string...)
     */
    protected abstract int titulo();

    /**
     * Rol que puede entrar ("cliente", "monitor", "nutricionista", "admin") o null si valen todos
     */
    protected abstract String rol();

    /**
     * Se llama una vez al abrir la pantalla (para preparar filtros, botones...)
     */
    protected void iniciar() { }

    /**
     * Se llama cada vez que la pantalla se enseña: lee de la base de datos y pinta
     */
    protected abstract void cargar();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        bd = new Consultas(this);
        if (!Utilidades.prepararPantalla(this, layout(), titulo(), rol(), getClass())) return;
        yo = Utilidades.usuarioLogado;
        lista = true;
        iniciar();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lista && Utilidades.usuarioLogado != null) {
            cargar();
            invalidateOptionsMenu(); // actualiza el número de la campana
            // Con la API: se descargan los cambios de los demás móviles y se vuelve a pintar
            Sincronizacion.enSegundoPlano(this, resultado -> {
                if (isFinishing() || isDestroyed() || Utilidades.usuarioLogado == null) return;
                if (resultado == Sincronizacion.SESION_CADUCADA) {
                    Utilidades.toast(this, getString(R.string.sesion_caducada));
                    Utilidades.cerrarSesion(this);
                } else if (resultado == Sincronizacion.OK) {
                    Utilidades.usuarioLogado = bd.buscarUsuario(yo.id);
                    if (Utilidades.usuarioLogado == null) {
                        Utilidades.cerrarSesion(this);
                        return;
                    }
                    yo = Utilidades.usuarioLogado;
                    cargar();
                    invalidateOptionsMenu();
                }
            });
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        Utilidades.crearMenu(this, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        return Utilidades.opcionMenu(this, item.getItemId()) || super.onOptionsItemSelected(item);
    }

    /**
     * Vacía y devuelve el contenedor de las pantallas con scroll (pantalla_scroll.xml)
     */
    protected LinearLayout contenido() {
        LinearLayout c = findViewById(R.id.contenido);
        c.removeAllViews();
        return c;
    }

    /**
     * Vuelve a cargar los datos (después de guardar o borrar algo)
     */
    protected void refrescar() {
        cargar();
        invalidateOptionsMenu();
    }
}
