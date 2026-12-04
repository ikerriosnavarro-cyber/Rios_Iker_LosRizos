package com.losrizos.api.servicio;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.losrizos.api.bd.Bd;
import com.losrizos.api.bd.Fechas;

/**
 * Paso de una semana a la siguiente (Consultas.actualizarSemana en la app).
 * <p>Las fechas de las clases son siempre las de la semana actual. Cuando empieza una semana nueva:
 * se dan los puntos de la que acaba, las reservas confirmadas pasan a "asistio", se vacía la lista
 * de espera y las clases cogen las fechas nuevas.</p>
 * <p>Está en su propia clase porque @Transactional solo funciona cuando se llama desde otro bean.</p>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Service
public class SemanaServicio {

    private final Bd bd;
    private final PuntosServicio puntos;

    /**
     * @param bd base de datos
     * @param puntos para dar los puntos de la semana que acaba
     */
    public SemanaServicio(Bd bd, PuntosServicio puntos) {
        this.bd = bd;
        this.puntos = puntos;
    }

    /**
     * Si ha cambiado la semana, la actualiza. Se llama al pedir el horario o las reservas
     * y además cada hora (por si nadie abre la app el lunes).
     */
    @Scheduled(cron = "0 1 * * * *", zone = "Europe/Madrid")
    @Transactional
    public void actualizar() {
        String lunes = Fechas.fechaDeDia(1).toString();
        if (lunes.equals(bd.texto("SELECT valor FROM configuracion WHERE clave = 'semana'"))) return;
        // FOR UPDATE bloquea la fila: si llegan dos peticiones a la vez, la segunda espera y ya ve la semana nueva
        if (lunes.equals(bd.texto("SELECT valor FROM configuracion WHERE clave = 'semana' FOR UPDATE"))) return;
        puntos.otorgarPuntos();
        bd.ejecutar("UPDATE reservas SET estado = 'asistio' WHERE estado = 'confirmada'");
        bd.ejecutar("DELETE FROM espera");
        for (int dia = 1; dia <= 7; dia++) {
            bd.ejecutar("UPDATE clases SET fecha = ? WHERE dia_semana = ?", Fechas.fechaDeDia(dia), dia);
        }
        bd.ejecutar("INSERT INTO configuracion (clave, valor) VALUES ('semana', ?) "
                + "ON CONFLICT (clave) DO UPDATE SET valor = EXCLUDED.valor", lunes);
    }
}
