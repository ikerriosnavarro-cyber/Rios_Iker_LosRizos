package com.example.rios_iker_losrizos.controladores;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.TarjetaAdapter;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;

import java.util.ArrayList;

/**
 * Seguimiento de los clientes activos: cumplimiento de los últimos 7 días y comentarios
 * (SeguimientoNutricionista en la web)
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class SeguimientoActivity extends PanelActivity {

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.seguimiento; }

    @Override
    protected String rol() { return "nutricionista"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        Utilidades.tituloSeccion(this, c, getString(R.string.seguimiento), getString(R.string.seguimiento_desc));
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.VERTICAL);
        c.addView(stats);

        ArrayList<String[]> vinculos = bd.vinculosDeNutri(yo.idPerfil, true);
        int sumaSemanal = 0, conDatos = 0, revisar = 0;
        if (vinculos.isEmpty()) Utilidades.vacio(this, c, getString(R.string.sin_clientes_seguir));

        for (String[] v : vinculos) {
            int clienteId = Integer.parseInt(v[1]);
            Usuario u = bd.buscarCliente(clienteId);
            Dieta d = bd.dietaVigente(clienteId);

            // Cumplimiento de los últimos 7 días (de hace 6 días a hoy)
            String[] dias = new String[7];
            int[] porcentajes = new int[7];
            int previstas = 0, hechas = 0;
            for (int i = 0; i < 7; i++) {
                String fecha = Utilidades.haceDias(6 - i);
                int[] p = d == null ? new int[]{0, 0} : bd.cumplimientoDia(d.asignacionId, d.id, fecha);
                previstas += p[0];
                hechas += p[1];
                porcentajes[i] = p[0] == 0 ? 0 : Math.round(p[1] * 100f / p[0]);
                dias[i] = Utilidades.diaCorto(this, Utilidades.diaSemanaDe(fecha)) + " " + p[1] + "/" + p[0];
            }
            Integer semanal = previstas == 0 ? null : Math.round(hechas * 100f / previstas);
            String ultimo = bd.ultimoDiario(clienteId);
            Integer diasSin = ultimo.isEmpty() ? null : diasEntre(ultimo, Utilidades.hoy());
            if (semanal != null) {
                conDatos++;
                sumaSemanal += semanal;
            }
            if ((semanal != null && semanal < 50) || diasSin == null || diasSin >= 3) revisar++;

            // Tarjeta del cliente
            LinearLayout p = Utilidades.panel(this, c);
            Utilidades.texto(this, p, u.nombreCompleto(), 1).setTextSize(17);
            Utilidades.texto(this, p, d == null ? getString(R.string.sin_dieta_vigente) : d.nombre, 2);
            LinearLayout etiquetas = new LinearLayout(this);
            p.addView(etiquetas);
            if (diasSin == null) etiqueta(etiquetas, getString(R.string.sin_diario_etiqueta), "warn");
            else if (diasSin >= 3) etiqueta(etiquetas, getString(R.string.dias_sin_anotar, diasSin), "warn");
            if (semanal != null) {
                etiqueta(etiquetas, getString(R.string.porcentaje_semanal, semanal), semanal >= 75 ? "ok" : semanal >= 50 ? "warn" : "bad");
            }
            if (previstas > 0) {
                LinearLayout barras = new LinearLayout(this);
                barras.setOrientation(LinearLayout.VERTICAL);
                barras.setPadding(0, Utilidades.dp(this, 8), 0, 0);
                p.addView(barras);
                Utilidades.grafica(this, barras, dias, porcentajes, R.color.verde, "%");
            }

            // Añadir comentario
            LinearLayout fila = new LinearLayout(this);
            fila.setPadding(0, Utilidades.dp(this, 10), 0, 0);
            p.addView(fila);
            EditText et = new EditText(this);
            et.setHint(R.string.comentario_seguimiento);
            et.setBackgroundResource(R.drawable.bg_campo);
            et.setTextSize(14);
            int pad = Utilidades.dp(this, 10);
            et.setPadding(pad, pad, pad, pad);
            fila.addView(et, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout zonaBoton = new LinearLayout(this);
            zonaBoton.setPadding(Utilidades.dp(this, 8), 0, 0, 0);
            fila.addView(zonaBoton);
            Utilidades.boton(this, zonaBoton, getString(R.string.anadir), R.layout.boton, x -> {
                String texto = et.getText().toString().trim();
                if (texto.length() < 3) {
                    et.setBackgroundResource(R.drawable.bg_campo_error);
                    Utilidades.toast(this, getString(R.string.v_comentario));
                    return;
                }
                bd.guardarSeguimiento(clienteId, yo.idPerfil, texto);
                Utilidades.toast(this, getString(R.string.ok_comentario));
                refrescar();
            }).setPadding(pad, 0, pad, 0);
            ((LinearLayout.LayoutParams) zonaBoton.getChildAt(0).getLayoutParams()).topMargin = 0;

            ArrayList<String[]> comentarios = bd.seguimientos(clienteId, yo.idPerfil);
            for (int i = 0; i < Math.min(5, comentarios.size()); i++) {
                TextView tv = Utilidades.texto(this, p, Utilidades.fechaCorta(comentarios.get(i)[0]) + " · " + comentarios.get(i)[1], 2);
                tv.setPadding(0, Utilidades.dp(this, 6), 0, 0);
            }
        }
        int media = conDatos == 0 ? 0 : sumaSemanal / conDatos;
        Utilidades.estadisticas(this, stats, new String[][]{
                {getString(R.string.cumplimiento_medio), media + "%", "", String.valueOf(media)},
                {getString(R.string.clientes_con_dieta), String.valueOf(conDatos), "", ""},
                {getString(R.string.necesitan_revision), String.valueOf(revisar), "", ""},
        });
    }

    private void etiqueta(LinearLayout fila, String texto, String tono) {
        TextView tv = new TextView(this);
        tv.setTextSize(11);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setPadding(Utilidades.dp(this, 10), Utilidades.dp(this, 3), Utilidades.dp(this, 10), Utilidades.dp(this, 3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, Utilidades.dp(this, 6), Utilidades.dp(this, 6), 0);
        fila.addView(tv, lp);
        TarjetaAdapter.ponerEtiqueta(tv, texto, tono);
    }

    /**
     * Días que hay entre dos fechas yyyy-MM-dd
     */
    private int diasEntre(String desde, String hasta) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
            return (int) ((f.parse(hasta).getTime() - f.parse(desde).getTime()) / 86400000L);
        } catch (Exception e) {
            return 0;
        }
    }
}
