package com.example.rios_iker_losrizos.controladores;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.example.rios_iker_losrizos.R;
import com.example.rios_iker_losrizos.adaptadores.Tarjeta;
import com.example.rios_iker_losrizos.modelo.Comida;
import com.example.rios_iker_losrizos.modelo.Dieta;
import com.example.rios_iker_losrizos.modelo.Usuario;
import com.example.rios_iker_losrizos.utilidades.Formulario;
import com.example.rios_iker_losrizos.utilidades.Utilidades;
import com.example.rios_iker_losrizos.utilidades.Validacion;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Nutrición del cliente con 4 pestañas (routes/cliente.nutricion.tsx):
 * Mi nutricionista · Mi dieta · Diario de comidas · Seguimiento
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class NutricionActivity extends PanelActivity {

    /**
     * Momentos del día (en la base de datos se guardan en castellano, como en la web)
     */
    public static final String[] MOMENTOS = {"Desayuno", "Media mañana", "Comida", "Merienda", "Cena", "Otro"};

    private int pestana = 0;
    private LinearLayout zona;

    @Override
    protected int layout() { return R.layout.pantalla_scroll; }

    @Override
    protected int titulo() { return R.string.nutricion; }

    @Override
    protected String rol() { return "cliente"; }

    @Override
    protected void cargar() {
        LinearLayout c = contenido();
        Utilidades.tituloSeccion(this, c, getString(R.string.nutricion), getString(R.string.nutricion_desc));
        // Pestañas en una fila que se puede desplazar
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.HORIZONTAL);
        hs.addView(rg);
        c.addView(hs);
        Utilidades.pestanas(this, rg, new String[]{getString(R.string.mi_nutricionista), getString(R.string.mi_dieta),
                getString(R.string.diario_comidas), getString(R.string.seguimiento)}, pestana, p -> {
            pestana = p;
            pintarPestana();
        });
        zona = new LinearLayout(this);
        zona.setOrientation(LinearLayout.VERTICAL);
        zona.setPadding(0, Utilidades.dp(this, 14), 0, 0);
        c.addView(zona);
        pintarPestana();
    }

    private void pintarPestana() {
        zona.removeAllViews();
        if (pestana == 0) miNutricionista();
        else if (pestana == 1) miDieta();
        else if (pestana == 2) diario();
        else seguimiento();
    }

    /**
     * --- Mi nutricionista: el vinculado o la lista para pedir seguimiento ---
     */
    private void miNutricionista() {
        int[] vinculo = bd.vinculoDeCliente(yo.idPerfil);
        if (vinculo != null) {
            Usuario n = bd.buscarNutricionista(vinculo[1]);
            Tarjeta t = new Tarjeta(n.idPerfil, n.nombreCompleto());
            t.avatar = Utilidades.iniciales(n.nombre, n.apellidos);
            t.subtitulo = n.especialidad;
            t.detalle = n.presentacion;
            t.etiqueta = getString(vinculo[2] == 1 ? R.string.activo : R.string.solicitud_pendiente);
            t.tono = vinculo[2] == 1 ? "ok" : "warn";
            t.fecha = n.email + " · " + n.telefono;
            Utilidades.pintarTarjetas(this, zona, new ArrayList<>(Arrays.asList(t)), null);
            return;
        }
        Utilidades.texto(this, zona, getString(R.string.elige_nutricionista), 2);
        ArrayList<Usuario> nutris = bd.listaNutricionistas(true);
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (Usuario n : nutris) {
            Tarjeta t = new Tarjeta(n.idPerfil, n.nombreCompleto());
            t.avatar = Utilidades.iniciales(n.nombre, n.apellidos);
            t.subtitulo = n.especialidad;
            t.detalle = n.presentacion;
            t.accion = getString(R.string.solicitar_seguimiento);
            lista.add(t);
        }
        Utilidades.pintarTarjetas(this, zona, lista, pos -> {
            Usuario n = nutris.get(pos);
            Utilidades.confirmar(this, getString(R.string.solicitar_seguimiento),
                    getString(R.string.solicitar_pregunta, n.nombreCompleto()), getString(R.string.solicitar), () -> {
                        bd.vincularNutricionista(yo.idPerfil, n.idPerfil, false);
                        Utilidades.toast(this, getString(R.string.ok_solicitud));
                        pintarPestana();
                    });
        });
    }

    /**
     * --- Mi dieta: comidas del plan; las de hoy se pueden marcar como cumplidas ---
     */
    private void miDieta() {
        Dieta d = bd.dietaVigente(yo.idPerfil);
        if (d == null) {
            Utilidades.vacio(this, zona, getString(R.string.sin_dieta));
            return;
        }
        LinearLayout p = Utilidades.panel(this, zona);
        Utilidades.texto(this, p, d.nombre, 1);
        Utilidades.texto(this, p, d.objetivo, 0);
        Utilidades.texto(this, p, d.observaciones, 2);
        Utilidades.texto(this, p, getString(R.string.desde_fecha, Utilidades.fechaCorta(d.fechaInicio)), 2);

        String hoy = Utilidades.hoy();
        int diaHoy = Utilidades.diaSemanaHoy();
        int diaActual = 0;
        LinearLayout panelDia = null;
        for (Comida k : bd.comidasDeDieta(d.id)) {
            if (k.diaSemana != diaActual) {
                diaActual = k.diaSemana;
                String titulo = Utilidades.nombreDia(this, diaActual) + (diaActual == diaHoy ? " · " + getString(R.string.hoy) : "");
                Utilidades.tituloSeccion(this, zona, titulo, diaActual == diaHoy ? getString(R.string.marca_cumplidas) : "");
                panelDia = Utilidades.panel(this, zona);
                if (diaActual == diaHoy) panelDia.setBackgroundResource(R.drawable.bg_puntos);
            }
            CheckBox cb = new CheckBox(this);
            cb.setText(getString(R.string.comida_linea, momento(this, k.momento), k.alimentos, k.cantidades));
            cb.setTextColor(getColor(R.color.marino));
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.naranja)));
            if (k.diaSemana == diaHoy) {
                cb.setChecked(bd.comidaCumplida(d.asignacionId, k.id, hoy));
                cb.setOnCheckedChangeListener((b, marcada) -> {
                    bd.marcarCumplimiento(d.asignacionId, k.id, hoy, marcada);
                    Utilidades.toast(this, getString(marcada ? R.string.ok_comida_cumplida : R.string.ok_comida_desmarcada));
                });
            } else {
                cb.setEnabled(false); // solo se marca lo de hoy
            }
            panelDia.addView(cb);
            if (!k.indicaciones.isEmpty()) Utilidades.texto(this, panelDia, k.indicaciones, 2);
        }
    }

    /**
     * --- Diario de comidas ---
     */
    private void diario() {
        Utilidades.boton(this, zona, getString(R.string.registrar_comida), R.layout.boton, v -> nuevaAnotacion());
        Utilidades.tituloSeccion(this, zona, getString(R.string.diario_comidas), getString(R.string.diario_desc));
        ArrayList<String[]> diario = bd.diario(yo.idPerfil, 100);
        if (diario.isEmpty()) {
            Utilidades.vacio(this, zona, getString(R.string.sin_diario));
            return;
        }
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (String[] a : diario) {
            Tarjeta t = new Tarjeta(Integer.parseInt(a[0]), momento(this, a[2]));
            t.derecha = Utilidades.fechaCorta(a[1]);
            t.subtitulo = a[3] + (a[4].isEmpty() ? "" : " · " + a[4]);
            t.detalle = a[5];
            t.accion = getString(R.string.eliminar);
            lista.add(t);
        }
        Utilidades.pintarTarjetas(this, zona, lista, pos -> Utilidades.confirmar(this, getString(R.string.eliminar_anotacion),
                getString(R.string.no_deshacer), getString(R.string.eliminar), () -> {
                    bd.borrarDiario(lista.get(pos).id);
                    Utilidades.toast(this, getString(R.string.ok_anotacion_eliminada));
                    pintarPestana();
                }));
    }

    private void nuevaAnotacion() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialogo_diario, null);
        EditText etFecha = v.findViewById(R.id.etFecha);
        EditText etAlimentos = v.findViewById(R.id.etAlimentos);
        EditText etCantidades = v.findViewById(R.id.etCantidades);
        EditText etComentario = v.findViewById(R.id.etComentario);
        Spinner spMomento = v.findViewById(R.id.spMomento);
        etFecha.setText(Utilidades.hoy());
        Formulario.cajaFecha(this, etFecha);
        Utilidades.rellenarLista(this, spMomento, momentosTraducidos(this));
        spMomento.setSelection(2); // Comida
        Formulario f = new Formulario()
                .campo(etFecha, v.findViewById(R.id.tvErrFecha),
                        x -> x.compareTo(Utilidades.hoy()) > 0 ? getString(R.string.v_fecha_futura) : null)
                .campo(etAlimentos, v.findViewById(R.id.tvErrAlimentos), x -> Validacion.texto(this, x, 2, R.string.los_alimentos));
        AlertDialog d = new AlertDialog.Builder(this).setTitle(R.string.registrar_comida_titulo).setView(v)
                .setPositiveButton(R.string.anadir_diario, null).setNegativeButton(R.string.cancelar, null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            if (!f.validar()) return;
            bd.guardarDiario(yo.idPerfil, etFecha.getText().toString(), MOMENTOS[spMomento.getSelectedItemPosition()],
                    etAlimentos.getText().toString(), etCantidades.getText().toString(), etComentario.getText().toString());
            d.dismiss();
            Utilidades.toast(this, getString(R.string.ok_comida_registrada));
            pintarPestana();
        });
    }

    /**
     * --- Seguimiento: % de cumplimiento y comentarios del nutricionista ---
     */
    private void seguimiento() {
        Dieta d = bd.dietaVigente(yo.idPerfil);
        LinearLayout p = Utilidades.panel(this, zona);
        TextView et = Utilidades.texto(this, p, getString(R.string.cumplimiento_plan), 2);
        et.setAllCaps(true);
        int porcentaje = d == null ? 0 : bd.porcentajePlan(d);
        TextView tv = Utilidades.texto(this, p, porcentaje + "%", 1);
        tv.setTextSize(34);
        tv.setTextColor(getColor(R.color.naranja));
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        pb.setProgress(porcentaje);
        Utilidades.colorBarra(pb, this, R.color.naranja);
        p.addView(pb, new LinearLayout.LayoutParams(-1, Utilidades.dp(this, 10)));
        if (d == null) Utilidades.texto(this, p, getString(R.string.sin_dieta), 2);

        Utilidades.tituloSeccion(this, zona, getString(R.string.comentarios_nutri), "");
        ArrayList<String[]> comentarios = bd.seguimientos(yo.idPerfil, 0);
        if (comentarios.isEmpty()) {
            Utilidades.vacio(this, zona, getString(R.string.sin_comentarios));
            return;
        }
        ArrayList<Tarjeta> lista = new ArrayList<>();
        for (String[] s : comentarios) {
            Tarjeta t = new Tarjeta(0, s[1]);
            t.fecha = Utilidades.fechaCorta(s[0]);
            lista.add(t);
        }
        Utilidades.pintarTarjetas(this, zona, lista, null);
    }

    // ---------- Momentos del día traducidos ----------

    public static final int[] TEXTOS_MOMENTO = {R.string.desayuno, R.string.media_manana, R.string.comida,
            R.string.merienda, R.string.cena, R.string.otro};

    /**
     * Momentos del día (desayuno, comida...) en el idioma de la app.
     * @param c contexto para leer los textos
     * @return lista para los desplegables
     */
    public static ArrayList<String> momentosTraducidos(android.content.Context c) {
        ArrayList<String> l = new ArrayList<>();
        for (int t : TEXTOS_MOMENTO) l.add(c.getString(t));
        return l;
    }

    /**
     * Traduce un momento guardado en la base de datos
     */
    public static String momento(android.content.Context c, String guardado) {
        for (int i = 0; i < MOMENTOS.length; i++) if (MOMENTOS[i].equals(guardado)) return c.getString(TEXTOS_MOMENTO[i]);
        return guardado;
    }

}
