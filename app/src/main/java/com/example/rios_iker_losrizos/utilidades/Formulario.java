package com.example.rios_iker_losrizos.utilidades;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.rios_iker_losrizos.R;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;

/**
 * Ayuda a validar un formulario como hace el componente Campo de la web:
 * cada caja tiene debajo un texto rojo con el error, que aparece mientras se escribe
 * (si la caja no está vacía) y, al pulsar Guardar, en todas las cajas que estén mal.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Formulario {

    /**
     * La regla que comprueba un valor: devuelve el error o null
     */
    public interface Regla {
        String comprobar(String valor);
    }

    private static class Campo {
        EditText caja;
        TextView error;
        Regla regla;
    }

    private final ArrayList<Campo> campos = new ArrayList<>();

    /**
     * Añade una caja con su texto de error y su regla
     */
    public Formulario campo(EditText caja, TextView error, Regla regla) {
        Campo c = new Campo();
        c.caja = caja;
        c.error = error;
        c.regla = regla;
        campos.add(c);
        caja.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                // Mientras escribe, solo se avisa si ya ha escrito algo
                mostrar(c, s.length() > 0);
            }
        });
        return this;
    }

    /**
     * Comprueba todo y enseña todos los errores. Devuelve true si está todo bien.
     */
    public boolean validar() {
        boolean bien = true;
        for (Campo c : campos) {
            if (!mostrar(c, true)) bien = false;
        }
        return bien;
    }

    /**
     * Quita los errores (al abrir el formulario de nuevo)
     */
    public void limpiar() {
        for (Campo c : campos) {
            c.error.setVisibility(View.GONE);
            c.caja.setBackgroundResource(R.drawable.bg_campo);
        }
    }

    private boolean mostrar(Campo c, boolean enseñar) {
        String error = c.regla.comprobar(c.caja.getText().toString());
        if (error != null && enseñar) {
            c.error.setText(error);
            c.error.setVisibility(View.VISIBLE);
            c.caja.setBackgroundResource(R.drawable.bg_campo_error);
        } else {
            c.error.setVisibility(View.GONE);
            c.caja.setBackgroundResource(R.drawable.bg_campo);
        }
        return error == null;
    }

    /**
     * En una lista desplegable con "Selecciona…" en la posición 0: al elegir una opción buena
     * se quita el texto rojo de error (igual que en las cajas mientras se escribe)
     */
    public static void quitarErrorAlElegir(Spinner lista, TextView error) {
        lista.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> padre, View vista, int posicion, long id) {
                if (posicion > 0) error.setVisibility(View.GONE);
            }

            @Override
            public void onNothingSelected(AdapterView<?> padre) {
            }
        });
    }

    // ---------- Cajas de fecha y hora ----------

    /**
     * Convierte una caja en un selector de fecha (se guarda como yyyy-MM-dd)
     */
    public static void cajaFecha(Activity a, EditText caja) {
        caja.setFocusable(false);
        caja.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            String actual = caja.getText().toString();
            if (actual.length() == 10) {
                cal.set(Integer.parseInt(actual.substring(0, 4)), Integer.parseInt(actual.substring(5, 7)) - 1,
                        Integer.parseInt(actual.substring(8, 10)));
            }
            new DatePickerDialog(a, (vista, anio, mes, dia) ->
                    caja.setText(String.format(Locale.US, "%04d-%02d-%02d", anio, mes + 1, dia)),
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });
    }

    /**
     * Convierte una caja en un selector de hora (HH:mm)
     */
    public static void cajaHora(Activity a, EditText caja) {
        caja.setFocusable(false);
        caja.setOnClickListener(v -> {
            String actual = caja.getText().toString();
            int h = 10, m = 0;
            if (actual.matches("\\d\\d:\\d\\d")) {
                h = Integer.parseInt(actual.substring(0, 2));
                m = Integer.parseInt(actual.substring(3, 5));
            }
            new TimePickerDialog(a, (vista, hora, minuto) ->
                    caja.setText(String.format(Locale.US, "%02d:%02d", hora, minuto)), h, m, true).show();
        });
    }
}
