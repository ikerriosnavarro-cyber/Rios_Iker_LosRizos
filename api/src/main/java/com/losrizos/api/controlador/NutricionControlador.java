package com.losrizos.api.controlador;

import java.time.LocalDate;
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
import com.losrizos.api.servicio.NutricionServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Nutrición: lo que hace el cliente (pedir nutricionista, ver su dieta, diario) y lo que hace
 * el nutricionista (aceptar clientes, crear dietas, asignarlas y comentar).
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@Tag(name = "6. Nutrición", description = "Vínculos, dietas, cumplimiento, diario y seguimiento")
public class NutricionControlador {

    private final NutricionServicio nutri;

    /** @param nutri servicio de nutrición */
    public NutricionControlador(NutricionServicio nutri) {
        this.nutri = nutri;
    }

    // ---------------------------------------------------------------- cliente

    /**
     * @param yo cliente
     * @return su vínculo vivo o vacío
     */
    @Operation(summary = "Mi nutricionista (cliente)")
    @Roles("cliente")
    @GetMapping("/api/nutricion/vinculo")
    public Map<String, Object> miVinculo(Yo yo) {
        Map<String, Object> v = nutri.vinculoDeCliente(yo.clienteId());
        return v == null ? Map.of() : v;
    }

    /**
     * @param yo cliente
     * @param p nutricionista
     * @return el vínculo (solicitado)
     */
    @Operation(summary = "Pedir nutricionista (cliente)", description = "Termina el vínculo anterior: solo se puede tener uno")
    @Roles("cliente")
    @PostMapping("/api/nutricion/vinculo")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> solicitar(Yo yo, @Valid @RequestBody Peticiones.Vinculo p) {
        return nutri.solicitar(yo.clienteId(), p.nutricionistaId());
    }

    /** @param yo cliente que deja a su nutricionista */
    @Operation(summary = "Dejar a mi nutricionista (cliente)")
    @Roles("cliente")
    @DeleteMapping("/api/nutricion/vinculo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void terminar(Yo yo) {
        nutri.terminarVinculo(yo.clienteId());
    }

    /**
     * @param yo cliente
     * @param fecha día (por defecto hoy)
     * @return su dieta vigente con las comidas de ese día, o vacío
     */
    @Operation(summary = "Mi dieta (cliente)")
    @Roles("cliente")
    @GetMapping("/api/nutricion/mi-dieta")
    public Map<String, Object> miDieta(Yo yo, @RequestParam(required = false) LocalDate fecha) {
        Map<String, Object> d = nutri.miDieta(yo.clienteId(), fecha);
        return d == null ? Map.of() : d;
    }

    /**
     * @param yo cliente
     * @param p comida, día y si la ha cumplido
     * @return la dieta de ese día actualizada
     */
    @Operation(summary = "Marcar comida hecha (cliente)")
    @Roles("cliente")
    @PutMapping("/api/nutricion/cumplimiento")
    public Map<String, Object> marcar(Yo yo, @Valid @RequestBody Peticiones.Cumplimiento p) {
        return nutri.marcar(yo.clienteId(), p);
    }

    /**
     * @param yo cliente
     * @return su diario
     */
    @Operation(summary = "Mi diario de comidas (cliente)")
    @Roles("cliente")
    @GetMapping("/api/nutricion/diario")
    public List<Map<String, Object>> diario(Yo yo) {
        return nutri.diario(yo.clienteId(), 50);
    }

    /**
     * @param yo cliente
     * @param p anotación
     * @return el diario actualizado
     */
    @Operation(summary = "Apuntar comida en el diario (cliente)")
    @Roles("cliente")
    @PostMapping("/api/nutricion/diario")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Map<String, Object>> apuntar(Yo yo, @Valid @RequestBody Peticiones.Diario p) {
        return nutri.guardarDiario(yo.clienteId(), p);
    }

    /**
     * @param yo cliente
     * @param id anotación
     */
    @Operation(summary = "Borrar anotación del diario (cliente)")
    @Roles("cliente")
    @DeleteMapping("/api/nutricion/diario/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarDiario(Yo yo, @PathVariable long id) {
        nutri.borrarDiario(yo.clienteId(), id);
    }

    /**
     * @param yo cliente
     * @return comentarios de su nutricionista
     */
    @Operation(summary = "Comentarios de seguimiento (cliente)")
    @Roles("cliente")
    @GetMapping("/api/nutricion/seguimientos")
    public List<Map<String, Object>> misSeguimientos(Yo yo) {
        return nutri.seguimientos(yo.clienteId(), 0);
    }

    // ---------------------------------------------------------------- nutricionista

    /**
     * @param yo nutricionista
     * @param soloActivos sin las solicitudes pendientes
     * @return sus clientes
     */
    @Operation(summary = "Mis clientes (nutricionista)", description = "Con su dieta vigente y la fecha del último diario")
    @Roles("nutricionista")
    @GetMapping("/api/nutricion/clientes")
    public List<Map<String, Object>> clientes(Yo yo, @RequestParam(defaultValue = "false") boolean soloActivos) {
        return nutri.clientesDeNutri(yo.nutriId(), soloActivos);
    }

    /**
     * @param yo nutricionista
     * @param clienteId cliente vinculado
     * @return dieta, diario y comentarios del cliente
     */
    @Operation(summary = "Ficha de un cliente (nutricionista)")
    @Roles("nutricionista")
    @GetMapping("/api/nutricion/clientes/{clienteId}")
    public Map<String, Object> ficha(Yo yo, @PathVariable long clienteId) {
        return nutri.fichaCliente(yo.nutriId(), clienteId);
    }

    /**
     * @param yo nutricionista
     * @param id vínculo
     */
    @Operation(summary = "Aceptar solicitud (nutricionista)")
    @Roles("nutricionista")
    @PostMapping("/api/nutricion/vinculos/{id}/aceptar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void aceptar(Yo yo, @PathVariable long id) {
        nutri.aceptar(yo.nutriId(), id);
    }

    /**
     * @param yo nutricionista (las suyas) o admin (todas)
     * @param soloActivas sin las archivadas
     * @return dietas
     */
    @Operation(summary = "Dietas")
    @Roles({"nutricionista", "admin"})
    @GetMapping("/api/dietas")
    public List<Map<String, Object>> dietas(Yo yo, @RequestParam(defaultValue = "false") boolean soloActivas) {
        return nutri.dietas(yo.esAdmin() ? 0 : yo.nutriId(), soloActivas);
    }

    /**
     * @param yo nutricionista dueño o admin
     * @param id dieta
     * @return dieta con sus comidas
     */
    @Operation(summary = "Una dieta con sus comidas")
    @Roles({"nutricionista", "admin"})
    @GetMapping("/api/dietas/{id}")
    public Map<String, Object> dieta(Yo yo, @PathVariable long id) {
        if (yo.esNutri()) nutri.comprobarDieta(yo.nutriId(), id);
        return nutri.dieta(id);
    }

    /**
     * @param yo nutricionista
     * @param p datos
     * @return dieta creada
     */
    @Operation(summary = "Crear dieta (nutricionista)")
    @Roles("nutricionista")
    @PostMapping("/api/dietas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearDieta(Yo yo, @Valid @RequestBody Peticiones.Dieta p) {
        return nutri.guardarDieta(yo.nutriId(), 0, p);
    }

    /**
     * @param yo nutricionista
     * @param id dieta
     * @param p datos
     * @return dieta guardada
     */
    @Operation(summary = "Editar dieta (nutricionista)")
    @Roles("nutricionista")
    @PutMapping("/api/dietas/{id}")
    public Map<String, Object> editarDieta(Yo yo, @PathVariable long id, @Valid @RequestBody Peticiones.Dieta p) {
        if (id == 0) throw ErrorApi.noExiste("Esa dieta no existe.");
        return nutri.guardarDieta(yo.nutriId(), id, p);
    }

    /**
     * @param yo nutricionista
     * @param id dieta
     * @param p comida
     * @return dieta con la comida añadida
     */
    @Operation(summary = "Añadir comida a una dieta (nutricionista)")
    @Roles("nutricionista")
    @PostMapping("/api/dietas/{id}/comidas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearComida(Yo yo, @PathVariable long id, @Valid @RequestBody Peticiones.Comida p) {
        return nutri.guardarComida(yo.nutriId(), id, 0, p);
    }

    /**
     * @param yo nutricionista
     * @param id dieta
     * @param comidaId comida
     * @param p datos
     * @return dieta actualizada
     */
    @Operation(summary = "Editar comida (nutricionista)")
    @Roles("nutricionista")
    @PutMapping("/api/dietas/{id}/comidas/{comidaId}")
    public Map<String, Object> editarComida(Yo yo, @PathVariable long id, @PathVariable long comidaId, @Valid @RequestBody Peticiones.Comida p) {
        if (comidaId == 0) throw ErrorApi.noExiste("Esa comida no existe.");
        return nutri.guardarComida(yo.nutriId(), id, comidaId, p);
    }

    /**
     * @param yo nutricionista
     * @param id dieta
     * @param comidaId comida
     */
    @Operation(summary = "Borrar comida (nutricionista)")
    @Roles("nutricionista")
    @DeleteMapping("/api/dietas/{id}/comidas/{comidaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrarComida(Yo yo, @PathVariable long id, @PathVariable long comidaId) {
        nutri.borrarComida(yo.nutriId(), id, comidaId);
    }

    /**
     * @param yo nutricionista
     * @param p cliente y dieta
     */
    @Operation(summary = "Asignar dieta a un cliente (nutricionista)", description = "La dieta anterior pasa a finalizada")
    @Roles("nutricionista")
    @PostMapping("/api/dietas/asignar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void asignar(Yo yo, @Valid @RequestBody Peticiones.Asignar p) {
        nutri.asignar(yo.nutriId(), p);
    }

    /**
     * @param yo nutricionista
     * @param p cliente y comentario
     */
    @Operation(summary = "Escribir comentario de seguimiento (nutricionista)")
    @Roles("nutricionista")
    @PostMapping("/api/nutricion/seguimientos")
    @ResponseStatus(HttpStatus.CREATED)
    public void comentar(Yo yo, @Valid @RequestBody Peticiones.Seguimiento p) {
        nutri.guardarSeguimiento(yo.nutriId(), p);
    }

    // ---------------------------------------------------------------- administrador

    /**
     * @param p cliente y nutricionista
     */
    @Operation(summary = "Vincular cliente con nutricionista (admin)", description = "Queda activo directamente")
    @Roles("admin")
    @PostMapping("/api/admin/vinculos")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void vincular(@Valid @RequestBody Peticiones.VinculoAdmin p) {
        nutri.vincularDirecto(p.clienteId(), p.nutricionistaId());
    }

    /**
     * @param p cliente, nutricionista y dieta
     */
    @Operation(summary = "Asignar plan a un cliente (admin)", description = "Si hace falta, vincula al cliente con el autor del plan")
    @Roles("admin")
    @PostMapping("/api/admin/asignaciones")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void asignarAdmin(@Valid @RequestBody Peticiones.Asignar p) {
        nutri.asignarComoAdmin(p);
    }
}
