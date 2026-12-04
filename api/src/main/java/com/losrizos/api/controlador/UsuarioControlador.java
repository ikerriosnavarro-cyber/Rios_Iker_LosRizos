package com.losrizos.api.controlador;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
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
import com.losrizos.api.servicio.UsuarioServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Gestión de clientes, monitores y nutricionistas.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@Tag(name = "2. Usuarios", description = "Clientes, monitores y nutricionistas")
public class UsuarioControlador {

    private final UsuarioServicio usuarios;

    /** @param usuarios servicio de usuarios */
    public UsuarioControlador(UsuarioServicio usuarios) {
        this.usuarios = usuarios;
    }

    // ---------------------------------------------------------------- clientes

    /**
     * @param q búsqueda
     * @param estado activo, inactivo o vacío
     * @return clientes
     */
    @Operation(summary = "Lista de clientes (admin)")
    @Roles("admin")
    @GetMapping("/api/clientes")
    public List<Map<String, Object>> clientes(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String estado) {
        return usuarios.clientes(q, estado);
    }

    /**
     * @param id cliente
     * @return el cliente y cuántas reservas activas tiene
     */
    @Operation(summary = "Un cliente (admin)")
    @Roles("admin")
    @GetMapping("/api/clientes/{id}")
    public Map<String, Object> cliente(@PathVariable long id) {
        Map<String, Object> c = usuarios.cliente(id);
        c.put("reservasActivas", usuarios.reservasActivas(id));
        return c;
    }

    /**
     * @param p datos
     * @return el cliente creado
     */
    @Operation(summary = "Crear cliente (admin)")
    @Roles("admin")
    @PostMapping("/api/clientes")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearCliente(@Valid @RequestBody Peticiones.Usuario p) {
        return usuarios.guardar("cliente", 0, p);
    }

    /**
     * @param id cliente
     * @param p datos (password vacía = no se cambia)
     * @return el cliente guardado
     */
    @Operation(summary = "Editar cliente (admin)")
    @Roles("admin")
    @PutMapping("/api/clientes/{id}")
    public Map<String, Object> editarCliente(@PathVariable long id, @Valid @RequestBody Peticiones.Usuario p) {
        return usuarios.guardar("cliente", id, p);
    }

    /**
     * @param id cliente
     * @param p estado nuevo
     */
    @Operation(summary = "Activar o desactivar cliente (admin)")
    @Roles("admin")
    @RequestMapping(path = "/api/clientes/{id}/estado", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void estadoCliente(@PathVariable long id, @Valid @RequestBody Peticiones.Estado p) {
        usuarios.cambiarEstado("clientes", id, p.estado());
    }

    /** @param id cliente que se borra con todo lo suyo */
    @Operation(summary = "Borrar cliente (admin)")
    @Roles("admin")
    @DeleteMapping("/api/clientes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarCliente(@PathVariable long id) {
        usuarios.borrar("clientes", id);
    }

    // ---------------------------------------------------------------- monitores

    /**
     * @param q búsqueda
     * @return monitores
     */
    @Operation(summary = "Lista de monitores (admin)")
    @Roles("admin")
    @GetMapping("/api/monitores")
    public List<Map<String, Object>> monitores(@RequestParam(defaultValue = "") String q) {
        return usuarios.monitores(q);
    }

    /**
     * @param id monitor
     * @return el monitor
     */
    @Operation(summary = "Un monitor (admin)")
    @Roles("admin")
    @GetMapping("/api/monitores/{id}")
    public Map<String, Object> monitor(@PathVariable long id) {
        return usuarios.monitor(id);
    }

    /**
     * @param p datos
     * @return el monitor creado
     */
    @Operation(summary = "Crear monitor (admin)")
    @Roles("admin")
    @PostMapping("/api/monitores")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearMonitor(@Valid @RequestBody Peticiones.Usuario p) {
        return usuarios.guardar("monitor", 0, p);
    }

    /**
     * @param id monitor
     * @param p datos
     * @return el monitor guardado
     */
    @Operation(summary = "Editar monitor (admin)")
    @Roles("admin")
    @PutMapping("/api/monitores/{id}")
    public Map<String, Object> editarMonitor(@PathVariable long id, @Valid @RequestBody Peticiones.Usuario p) {
        return usuarios.guardar("monitor", id, p);
    }

    /**
     * @param id monitor
     * @param p estado nuevo
     */
    @Operation(summary = "Activar o desactivar monitor (admin)")
    @Roles("admin")
    @RequestMapping(path = "/api/monitores/{id}/estado", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void estadoMonitor(@PathVariable long id, @Valid @RequestBody Peticiones.Estado p) {
        usuarios.cambiarEstado("monitores", id, p.estado());
    }

    /** @param id monitor que se borra (y sus clases) */
    @Operation(summary = "Borrar monitor (admin)")
    @Roles("admin")
    @DeleteMapping("/api/monitores/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarMonitor(@PathVariable long id) {
        usuarios.borrar("monitores", id);
    }

    // ---------------------------------------------------------------- nutricionistas

    /**
     * @param yo usuario (el admin ve también los inactivos)
     * @return nutricionistas
     */
    @Operation(summary = "Lista de nutricionistas")
    @GetMapping("/api/nutricionistas")
    public List<Map<String, Object>> nutricionistas(Yo yo) {
        return usuarios.nutricionistas(!yo.esAdmin());
    }

    /**
     * @param id nutricionista
     * @return sus datos
     */
    @Operation(summary = "Un nutricionista")
    @GetMapping("/api/nutricionistas/{id}")
    public Map<String, Object> nutricionista(@PathVariable long id) {
        return usuarios.nutricionista(id);
    }

    /**
     * @param id nutricionista
     * @param p estado nuevo
     */
    @Operation(summary = "Activar o desactivar nutricionista (admin)")
    @Roles("admin")
    @RequestMapping(path = "/api/nutricionistas/{id}/estado", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void estadoNutri(@PathVariable long id, @Valid @RequestBody Peticiones.Estado p) {
        usuarios.cambiarEstado("nutricionistas", id, p.estado());
    }

    /** @param id nutricionista que se borra */
    @Operation(summary = "Borrar nutricionista (admin)")
    @Roles("admin")
    @DeleteMapping("/api/nutricionistas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarNutri(@PathVariable long id) {
        usuarios.borrar("nutricionistas", id);
    }
}
