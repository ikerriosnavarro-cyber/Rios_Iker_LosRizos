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
import com.losrizos.api.error.ErrorApi;
import com.losrizos.api.seguridad.Roles;
import com.losrizos.api.seguridad.Yo;
import com.losrizos.api.servicio.CentroServicio;
import com.losrizos.api.servicio.DatosEjemplo;
import com.losrizos.api.servicio.ReservaServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Actividades, salas, horario de clases, configuración y estadísticas del centro.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@Tag(name = "3. Centro", description = "Actividades, salas, clases, configuración y estadísticas")
public class CentroControlador {

    private final CentroServicio centro;
    private final ReservaServicio reservas;
    private final DatosEjemplo datos;

    /**
     * @param centro servicio del centro
     * @param reservas para los alumnos de una clase
     * @param datos para restablecer los datos de ejemplo
     */
    public CentroControlador(CentroServicio centro, ReservaServicio reservas, DatosEjemplo datos) {
        this.centro = centro;
        this.reservas = reservas;
        this.datos = datos;
    }

    // ---------------------------------------------------------------- actividades

    /** @return catálogo de actividades */
    @Operation(summary = "Actividades")
    @GetMapping("/api/actividades")
    public List<Map<String, Object>> actividades() {
        return centro.actividades();
    }

    /**
     * @param id actividad
     * @return la actividad
     */
    @Operation(summary = "Una actividad")
    @GetMapping("/api/actividades/{id}")
    public Map<String, Object> actividad(@PathVariable long id) {
        return centro.actividad(id);
    }

    /**
     * @param p datos
     * @return actividad creada
     */
    @Operation(summary = "Crear actividad (admin)")
    @Roles("admin")
    @PostMapping("/api/actividades")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearActividad(@Valid @RequestBody Peticiones.Actividad p) {
        return centro.guardarActividad(0, p);
    }

    /**
     * @param id actividad
     * @param p datos
     * @return actividad guardada
     */
    @Operation(summary = "Editar actividad (admin)", description = "Si cambia la duración se recalcula la hora de fin de sus clases")
    @Roles("admin")
    @PutMapping("/api/actividades/{id}")
    public Map<String, Object> editarActividad(@PathVariable long id, @Valid @RequestBody Peticiones.Actividad p) {
        return centro.guardarActividad(id, p);
    }

    /** @param id actividad que se borra */
    @Operation(summary = "Borrar actividad (admin)", description = "Borra también sus clases y reservas")
    @Roles("admin")
    @DeleteMapping("/api/actividades/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarActividad(@PathVariable long id) {
        centro.borrarActividad(id);
    }

    // ---------------------------------------------------------------- salas

    /** @return salas */
    @Operation(summary = "Salas")
    @GetMapping("/api/salas")
    public List<Map<String, Object>> salas() {
        return centro.salas();
    }

    /**
     * @param p datos
     * @return sala creada
     */
    @Operation(summary = "Crear sala (admin)")
    @Roles("admin")
    @PostMapping("/api/salas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearSala(@Valid @RequestBody Peticiones.Sala p) {
        return centro.guardarSala(0, p);
    }

    /**
     * @param id sala
     * @param p datos
     * @return sala guardada
     */
    @Operation(summary = "Editar sala (admin)")
    @Roles("admin")
    @PutMapping("/api/salas/{id}")
    public Map<String, Object> editarSala(@PathVariable long id, @Valid @RequestBody Peticiones.Sala p) {
        return centro.guardarSala(id, p);
    }

    /** @param id sala que se borra */
    @Operation(summary = "Borrar sala (admin)", description = "Borra también sus clases")
    @Roles("admin")
    @DeleteMapping("/api/salas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarSala(@PathVariable long id) {
        centro.borrarSala(id);
    }

    // ---------------------------------------------------------------- clases

    /**
     * @param dia 1 a 7 (0 = todos)
     * @param actividad id de actividad (0 = todas)
     * @param monitor id de monitor (0 = todos)
     * @param q búsqueda por actividad
     * @return horario de la semana
     */
    @Operation(summary = "Horario de la semana", description = "Cada clase lleva sus plazas ocupadas y cuántos hay en espera")
    @GetMapping("/api/clases")
    public List<Map<String, Object>> clases(@RequestParam(defaultValue = "0") int dia, @RequestParam(defaultValue = "0") long actividad,
            @RequestParam(defaultValue = "0") long monitor, @RequestParam(defaultValue = "") String q) {
        return centro.clases(dia, actividad, monitor, q);
    }

    /**
     * @param yo monitor
     * @param dia 1 a 7 (0 = todos)
     * @return sus clases
     */
    @Operation(summary = "Mis clases (monitor)")
    @Roles("monitor")
    @GetMapping("/api/clases/mias")
    public List<Map<String, Object>> misClases(Yo yo, @RequestParam(defaultValue = "0") int dia) {
        return centro.clases(dia, 0, yo.monitorId(), "");
    }

    /**
     * @param id clase
     * @return la clase
     */
    @Operation(summary = "Una clase")
    @GetMapping("/api/clases/{id}")
    public Map<String, Object> clase(@PathVariable long id) {
        return centro.clase(id);
    }

    /**
     * @param yo administrador o el monitor de la clase
     * @param id clase
     * @return alumnos apuntados
     */
    @Operation(summary = "Alumnos de una clase (admin o su monitor)")
    @Roles({"admin", "monitor"})
    @GetMapping("/api/clases/{id}/alumnos")
    public List<Map<String, Object>> alumnos(Yo yo, @PathVariable long id) {
        Map<String, Object> k = centro.clase(id);
        if (yo.esMonitor() && ((Number) k.get("monitorId")).longValue() != yo.perfilId()) {
            throw ErrorApi.prohibido("Esa clase no es tuya.");
        }
        return reservas.deClase(id);
    }

    /**
     * @param p datos
     * @return clase creada
     */
    @Operation(summary = "Crear clase (admin)", description = "No deja que el monitor o la sala tengan dos clases a la vez")
    @Roles("admin")
    @PostMapping("/api/clases")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearClase(@Valid @RequestBody Peticiones.Clase p) {
        return centro.guardarClase(0, p);
    }

    /**
     * @param id clase
     * @param p datos
     * @return clase guardada
     */
    @Operation(summary = "Editar clase (admin)")
    @Roles("admin")
    @PutMapping("/api/clases/{id}")
    public Map<String, Object> editarClase(@PathVariable long id, @Valid @RequestBody Peticiones.Clase p) {
        return centro.guardarClase(id, p);
    }

    /** @param id clase que se borra */
    @Operation(summary = "Borrar clase (admin)")
    @Roles("admin")
    @DeleteMapping("/api/clases/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarClase(@PathVariable long id) {
        centro.borrarClase(id);
    }

    // ---------------------------------------------------------------- configuración y estadísticas

    /** @return datos del centro */
    @Operation(summary = "Datos del centro")
    @GetMapping("/api/configuracion")
    public Map<String, Object> configuracion() {
        return centro.configuracion();
    }

    /**
     * @param datos nombre, correo, telefono y/o horario
     * @return configuración guardada
     */
    @Operation(summary = "Guardar datos del centro (admin)")
    @Roles("admin")
    @PutMapping("/api/configuracion")
    public Map<String, Object> guardarConfiguracion(@RequestBody Map<String, String> datos) {
        return centro.guardarConfiguracion(datos);
    }

    /** @return números para el panel del administrador */
    @Operation(summary = "Estadísticas (admin)")
    @Roles("admin")
    @GetMapping("/api/estadisticas")
    public Map<String, Object> estadisticas() {
        return centro.estadisticas();
    }

    /** Vuelve a los datos de ejemplo. Borra todo lo demás. */
    @Operation(summary = "Restablecer datos de ejemplo (admin)", description = "¡Borra todos los datos y cierra todas las sesiones!")
    @Roles("admin")
    @PostMapping("/api/admin/restablecer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restablecer() {
        datos.restablecer();
    }
}
