package com.losrizos.api.bd;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

/**
 * Fechas en hora de España (el servidor de Render está en otra zona horaria).
 * Son las mismas cuentas que hacía Utilidades en la app.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public final class Fechas {

    /** Zona horaria del centro. */
    public static final ZoneId ZONA = ZoneId.of("Europe/Madrid");

    private Fechas() {
    }

    /** @return el día de hoy */
    public static LocalDate hoy() {
        return LocalDate.now(ZONA);
    }

    /** @return fecha y hora actuales */
    public static LocalDateTime ahora() {
        return LocalDateTime.now(ZONA).withNano(0);
    }

    /**
     * @param dias días hacia atrás
     * @return la fecha de hace unos días
     */
    public static LocalDate haceDias(int dias) {
        return hoy().minusDays(dias);
    }

    /**
     * Fecha del día indicado de la semana actual.
     * @param diaSemana 1 = lunes ... 7 = domingo
     * @return la fecha
     */
    public static LocalDate fechaDeDia(int diaSemana) {
        return hoy().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(diaSemana - 1L);
    }
}
