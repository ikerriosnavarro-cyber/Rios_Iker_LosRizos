package com.example.rios_iker_losrizos.utilidades;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Las contraseñas no se guardan tal cual en la base de datos: se guarda "sal:resumen".
 * - La sal son 16 bytes al azar, distintos para cada contraseña (así dos usuarios con la
 * misma contraseña no tienen el mismo texto guardado).
 * - El resumen es SHA-256 de la sal + la contraseña. No se puede dar la vuelta: para
 * comprobar una contraseña se vuelve a calcular con la misma sal y se compara.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public class Cifrado {

    private static final SecureRandom AZAR = new SecureRandom();

    /**
     * Lo que se guarda en usuarios.password
     */
    public static String cifrar(String password) {
        byte[] sal = new byte[16];
        AZAR.nextBytes(sal);
        String salHex = hex(sal);
        return salHex + ":" + resumen(salHex, password);
    }

    /**
     * true si la contraseña escrita es la que se guardó
     */
    public static boolean coincide(String password, String guardado) {
        if (password == null || guardado == null) return false;
        int dosPuntos = guardado.indexOf(':');
        if (dosPuntos < 0) return false;
        String salHex = guardado.substring(0, dosPuntos);
        // MessageDigest.isEqual compara sin dar pistas por el tiempo que tarda
        return MessageDigest.isEqual(resumen(salHex, password).getBytes(StandardCharsets.UTF_8),
                guardado.substring(dosPuntos + 1).getBytes(StandardCharsets.UTF_8));
    }

    private static String resumen(String salHex, String password) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(salHex.getBytes(StandardCharsets.UTF_8));
            return hex(sha.digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 existe siempre en Android
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format(Locale.ROOT, "%02x", b));
        return sb.toString();
    }
}
