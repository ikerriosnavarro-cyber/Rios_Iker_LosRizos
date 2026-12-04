package com.losrizos.api.controlador;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.seguridad.Roles;
import com.losrizos.api.seguridad.Yo;
import com.losrizos.api.servicio.PuntosServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Puntos, premios y canjes.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@Tag(name = "5. Puntos", description = "Puntos, premios y canjes")
public class PuntosControlador {

    private final PuntosServicio puntos;

    /** @param puntos servicio de puntos */
    public PuntosControlador(PuntosServicio puntos) {
        this.puntos = puntos;
    }

    /**
     * @param yo cliente
     * @return saldo y movimientos
     */
    @Operation(summary = "Mis puntos (cliente)", description = "Antes de contar, da los puntos de las clases que ya han terminado")
    @Roles("cliente")
    @GetMapping("/api/puntos")
    public Map<String, Object> misPuntos(Yo yo) {
        return puntos.puntos(yo.clienteId());
    }

    /**
     * @param yo usuario (el admin ve también los premios desactivados)
     * @return catálogo
     */
    @Operation(summary = "Premios")
    @GetMapping("/api/recompensas")
    public List<Map<String, Object>> recompensas(Yo yo) {
        return puntos.recompensas(!yo.esAdmin());
    }

    /**
     * @param p datos
     * @return premio creado
     */
    @Operation(summary = "Crear premio (admin)")
    @Roles("admin")
    @PostMapping("/api/recompensas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crear(@Valid @RequestBody Peticiones.Recompensa p) {
        return puntos.guardarRecompensa(0, p);
    }

    /**
     * @param id premio
     * @param p datos
     * @return premio guardado
     */
    @Operation(summary = "Editar premio (admin)")
    @Roles("admin")
    @PutMapping("/api/recompensas/{id}")
    public Map<String, Object> editar(@PathVariable long id, @Valid @RequestBody Peticiones.Recompensa p) {
        return puntos.guardarRecompensa(id, p);
    }

    /** @param id premio que se borra */
    @Operation(summary = "Borrar premio (admin)")
    @Roles("admin")
    @DeleteMapping("/api/recompensas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(@PathVariable long id) {
        puntos.borrarRecompensa(id);
    }

    /**
     * @param yo cliente
     * @param id premio
     * @return canje con su código LR-XXXX
     */
    @Operation(summary = "Canjear premio (cliente)", description = "409 si no hay puntos suficientes")
    @Roles("cliente")
    @PostMapping("/api/recompensas/{id}/canjear")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> canjear(Yo yo, @PathVariable long id) {
        return puntos.canjear(yo.clienteId(), id);
    }

    /**
     * @param yo cliente (los suyos) o admin (todos)
     * @param codigo búsqueda por código
     * @return canjes
     */
    @Operation(summary = "Canjes", description = "El cliente ve los suyos y el admin todos")
    @Roles({"cliente", "admin"})
    @GetMapping("/api/canjes")
    public List<Map<String, Object>> canjes(Yo yo, @RequestParam(defaultValue = "") String codigo) {
        return puntos.canjes(yo.esAdmin() ? 0 : yo.clienteId(), codigo);
    }

    /** @param id canje entregado */
    @Operation(summary = "Marcar canje como entregado (admin)")
    @Roles("admin")
    @PostMapping("/api/canjes/{id}/entregado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void entregado(@PathVariable long id) {
        puntos.marcarEntregado(id);
    }
}
