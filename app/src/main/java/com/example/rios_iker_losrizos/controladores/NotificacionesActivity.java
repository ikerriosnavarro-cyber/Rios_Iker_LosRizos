package com.example.rios_iker_losrizos.controladores;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Notificaciones del usuario (PaginaNotificaciones en la web). La usan cliente, monitor y nutricionista.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class NotificacionesActivity extends ListaActivity {

    @Override
    protected int titulo() { return R.string.notificaciones; }

    @Override
    protected String rol() { return null; }

    @Override
    protected void preparar() {
        if (yo.esAdmin()) { // el administrador las ve en Configuración
            startActivity(new android.content.Intent(this, ConfiguracionActivity.class));
            finish();
            return;
        }
        ver(btnAccion);
        btnAccion.setText(R.string.marcar_leidas);
        btnAccion.setOnClickListener(v -> {
            bd.marcarLeidas(yo.id);
            Utilidades.toast(this, getString(R.string.ok_leidas));
            refrescar();
        });
    }

    @Override
    protected void cargar() {
        tvDescripcion.setText(getString(R.string.n_sin_leer, bd.noLeidas(yo.id)));
        ArrayList<String[]> avisos = bd.notificaciones(yo.id, 200);
        mostrar(Utilidades.tarjetasAvisos(this, avisos), getString(R.string.sin_notificaciones));
    }
}
