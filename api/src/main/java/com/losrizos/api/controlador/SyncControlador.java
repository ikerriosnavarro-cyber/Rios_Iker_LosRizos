package com.losrizos.api.controlador;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.losrizos.api.seguridad.Yo;
import com.losrizos.api.servicio.SyncServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * Copia de los datos para guardarla en el SQLite del móvil.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@Tag(name = "7. Sincronización", description = "Copia de la base de datos para la app")
public class SyncControlador {

    private final SyncServicio sync;

    /** @param sync servicio de sincronización */
    public SyncControlador(SyncServicio sync) {
        this.sync = sync;
    }

    /**
     * @param yo usuario
     * @return todas las tablas que necesita su rol
     */
    @Operation(summary = "Copia de los datos para el móvil", description = "Cada rol recibe solo lo que necesita. Nunca van las contraseñas.")
    @GetMapping("/api/sync")
    public Map<String, Object> copia(Yo yo) {
        return sync.copia(yo);
    }
}
