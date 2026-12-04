package com.example.rios_iker_losrizos.controladores;

import android.content.Intent;
import android.widget.LinearLayout;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

/**
 * Inicio del nutricionista (InicioNutricionista en la web)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class NutriInicioActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.inicio; }

    @Override
    protected String rol() { return "nutricionista"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        String nutri = String.valueOf(yo.idPerfil);
        LinearLayout saludo = Utilidades.panel(this, c);
        Utilidades.texto(this, saludo, getString(R.string.hola_nombre, yo.nombre), 1);
        Utilidades.texto(this, saludo, getString(R.string.nutri_colegiado, yo.especialidad, yo.colegiado), 2);

        int activos = bd.clientesActivosNutri(yo.idPerfil);
        int pendientes = bd.numero("SELECT COUNT(*) FROM vinculos_nutricion WHERE nutricionista_id = ? AND estado = 'solicitado'", nutri);
        int dietas = bd.numero("SELECT COUNT(*) FROM dietas WHERE nutricionista_id = ? AND estado = 'activa'", nutri);
        int anotaciones = bd.numero("SELECT COUNT(*) FROM diario_comidas d JOIN vinculos_nutricion v ON v.cliente_id = d.cliente_id "
                + "WHERE v.nutricionista_id = ? AND v.estado = 'activo' AND d.fecha = ?", nutri, Utilidades.hoy());
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.clientes_activos), String.valueOf(activos),
                        pendientes > 0 ? Utilidades.plural(this, R.plurals.n_solicitudes, 1, pendientes) : "", ""},
                {getString(R.string.dietas_activas), String.valueOf(dietas), "", ""},
                {getString(R.string.anotaciones_hoy), String.valueOf(anotaciones), "", ""},
        });
        Utilidades.boton(this, c, getString(R.string.mis_clientes), R.layout.boton,
                v -> startActivity(new Intent(this, NutriClientesActivity.class)));
        Utilidades.boton(this, c, getString(R.string.dietas), R.layout.boton_suave,
                v -> startActivity(new Intent(this, DietasActivity.class)));
        Utilidades.boton(this, c, getString(R.string.seguimiento), R.layout.boton_suave,
                v -> startActivity(new Intent(this, SeguimientoActivity.class)));
    }
}
