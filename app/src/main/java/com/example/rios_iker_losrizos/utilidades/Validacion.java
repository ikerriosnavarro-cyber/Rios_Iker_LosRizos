package com.example.rios_iker_losrizos.utilidades;

import android.content.Context;

import com.example.rios_iker_losrizos.R;

/**
 * Las mismas validaciones que validacion.ts de la web.
 * Cada método devuelve null si el dato está bien o el mensaje de error.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Validacion {

    private static final String SOLO_LETRAS = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñÀÈÒÏàèòïçÇ' -]+$";
    private static final String EMAIL = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$";
    private static final String TELEFONO = "^[6-9][0-9]{8}$";

    /**
     * esApellido = true cambia "El nombre" por "Los apellidos" en los mensajes
     */
    public static String nombre(Context c, String valor, boolean esApellido) {
        String v = valor.trim();
        if (v.isEmpty()) return c.getString(esApellido ? R.string.v_apellidos_obligatorios : R.string.v_nombre_obligatorio);
        if (v.length() < 2) return c.getString(esApellido ? R.string.v_apellidos_cortos : R.string.v_nombre_corto);
        if (!v.matches(SOLO_LETRAS)) return c.getString(esApellido ? R.string.v_apellidos_letras : R.string.v_nombre_letras);
        return null;
    }

    /**
     * Valida un correo electrónico.
     * @param c contexto (para el texto del error)
     * @param valor lo escrito
     * @return null si está bien o el texto del error
     */
    public static String email(Context c, String valor) {
        String v = valor.trim();
        if (v.isEmpty()) return c.getString(R.string.v_email_obligatorio);
        if (!v.contains("@")) return c.getString(R.string.v_email_arroba);
        if (!v.matches(EMAIL)) return c.getString(R.string.v_email_valido);
        return null;
    }

    /**
     * Valida un teléfono español de 9 cifras.
     * @param c contexto
     * @param valor lo escrito
     * @return null si está bien o el texto del error
     */
    public static String telefono(Context c, String valor) {
        String v = valor.trim();
        if (v.isEmpty()) return c.getString(R.string.v_telefono_obligatorio);
        if (!v.matches("^[0-9]+$")) return c.getString(R.string.v_telefono_numeros);
        if (!v.matches(TELEFONO)) return c.getString(R.string.v_telefono_formato);
        return null;
    }

    /**
     * opcional = true cuando al editar se puede dejar vacía para no cambiarla
     */
    public static String password(Context c, String valor, boolean opcional) {
        if (valor.isEmpty() && opcional) return null;
        if (valor.isEmpty()) return c.getString(R.string.v_password_obligatoria);
        if (valor.length() < 6) return c.getString(R.string.v_password_corta);
        if (!valor.matches(".*[A-ZÁÉÍÓÚÑ].*")) return c.getString(R.string.v_password_mayuscula);
        if (!valor.matches(".*[0-9].*")) return c.getString(R.string.v_password_numero);
        return null;
    }

    /**
     * Comprueba que las dos contraseñas coinciden.
     * @param c contexto
     * @param nueva contraseña nueva
     * @param repetida la misma, repetida
     * @return null si coinciden o el texto del error
     */
    public static String confirmacion(Context c, String nueva, String repetida) {
        if (repetida.isEmpty()) return c.getString(R.string.v_repite_password);
        if (!nueva.equals(repetida)) return c.getString(R.string.v_no_coinciden);
        return null;
    }

    /**
     * La fecha de alta no puede ser anterior a hoy (fechas en formato yyyy-MM-dd)
     */
    public static String fechaAlta(Context c, String valor) {
        if (valor.isEmpty()) return c.getString(R.string.v_alta_obligatoria);
        if (valor.compareTo(Utilidades.hoy()) < 0) return c.getString(R.string.v_alta_pasada);
        return null;
    }

    /**
     * La fecha de nacimiento no puede ser futura ni de antes de 1920
     */
    public static String fechaNacimiento(Context c, String valor) {
        if (valor.isEmpty()) return c.getString(R.string.v_nacimiento_obligatoria);
        if (valor.compareTo(Utilidades.hoy()) > 0) return c.getString(R.string.v_nacimiento_futura);
        if (Integer.parseInt(valor.substring(0, 4)) < 1920) return c.getString(R.string.v_nacimiento_revisa);
        return null;
    }

    /**
     * Texto con un mínimo de caracteres. etiqueta es el nombre del campo ("La descripción")
     */
    public static String texto(Context c, String valor, int minimo, int etiqueta) {
        if (valor.trim().length() < minimo) return c.getString(R.string.v_texto_minimo, c.getString(etiqueta), minimo);
        return null;
    }

    /**
     * Nombre de sala: letras y, como mucho, un número al final (Sala 1)
     */
    public static String nombreSala(Context c, String valor) {
        String v = valor.trim();
        if (v.isEmpty()) return c.getString(R.string.v_sala_obligatoria);
        if (v.length() < 3 || v.length() > 30) return c.getString(R.string.v_sala_longitud);
        if (!v.matches("^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ][A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]*([0-9]{1,2})?$")) return c.getString(R.string.v_sala_formato);
        return null;
    }

    /**
     * Número entero entre min y max
     */
    public static String numero(Context c, String valor, int min, int max) {
        int n;
        try {
            n = Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            return c.getString(R.string.v_numero);
        }
        if (n < min || n > max) return c.getString(R.string.v_entre, min, max);
        return null;
    }

    /**
     * Hora en formato HH:mm entre las 06:00 y las 22:00
     */
    public static String hora(Context c, String valor) {
        if (!valor.matches("^([01][0-9]|2[0-3]):[0-5][0-9]$")) return c.getString(R.string.v_hora);
        if (valor.compareTo("06:00") < 0 || valor.compareTo("22:00") > 0) return c.getString(R.string.v_hora_centro);
        return null;
    }

    /**
     * Pasa un texto a número sin que falle.
     * @param valor texto
     * @return el número o 0 si no es válido
     */
    public static int entero(String valor) {
        try {
            return Integer.parseInt(valor.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
