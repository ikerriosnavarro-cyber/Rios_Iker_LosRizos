package com.losrizos.api;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * API REST de Los Rizos Fit Hub. Guarda los datos en PostgreSQL (Supabase) para que
 * todos los móviles vean lo mismo: si un cliente reserva, la administradora lo ve al momento.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@SpringBootApplication
@EnableScheduling // para SemanaServicio (cambio de semana cada hora)
public class ApiApplication {

    /**
     * Arranca la API.
     * @param args argumentos de la línea de comandos
     */
    public static void main(String[] args) {
        // El servidor de Render está en hora UTC; el centro está en España
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
        SpringApplication.run(ApiApplication.class, args);
    }
}
