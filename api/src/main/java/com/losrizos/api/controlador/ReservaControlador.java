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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.seguridad.Roles;
import com.losrizos.api.seguridad.Yo;
import com.losrizos.api.servicio.Avisos;
import com.losrizos.api.servicio.CorreoServicio;
import com.losrizos.api.servicio.ReservaServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Reservas, lista de espera y notificaciones.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@Tag(name = "4. Reservas", description = "Reservas, lista de espera y notificaciones")
public class ReservaControlador {

    private final ReservaServicio reservas;
    private final Avisos avisos;
    private final CorreoServicio correos;

    /**
     * @param reservas servicio de reservas
     * @param avisos notificaciones
     * @param correos para guardar el idioma del cliente (el correo va en su idioma)
     */
    public ReservaControlador(ReservaServicio reservas, Avisos avisos, CorreoServicio correos) {
        this.reservas = reservas;
        this.avisos = avisos;
        this.correos = correos;
    }

    /**
     * @param q búsqueda por cliente
     * @param actividad id actividad (0 = todas)
     * @param monitor id monitor (0 = todos)
     * @param estado estado ("" = todos)
     * @param fecha yyyy-MM-dd ("" = todas)
     * @param limite máximo de filas
     * @return reservas
     */
    @Operation(summary = "Todas las reservas con filtros (admin)")
    @Roles("admin")
    @GetMapping("/api/reservas")
    public List<Map<String, Object>> lista(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") long actividad,
            @RequestParam(defaultValue = "0") long monitor, @RequestParam(defaultValue = "") String estado,
            @RequestParam(defaultValue = "") String fecha, @RequestParam(defaultValue = "500") int limite) {
        return reservas.lista(q, actividad, monitor, estado, fecha, Math.max(1, Math.min(limite, 2000)));
    }

    /**
     * @param yo cliente
     * @return sus reservas
     */
    @Operation(summary = "Mis reservas (cliente)")
    @Roles("cliente")
    @GetMapping("/api/reservas/mias")
    public List<Map<String, Object>> mias(Yo yo) {
        return reservas.deCliente(yo.clienteId());
    }

    /**
     * @param yo cliente
     * @param p clase
     * @param idioma idioma de la app (es, en, fr, ca o eu)
     * @return la reserva
     */
    @Operation(summary = "Reservar plaza (cliente)", description = "409 si ya la tiene o si la clase está llena. "
            + "Le llega un correo de confirmación en el idioma de la cabecera Accept-Language.")
    @Roles("cliente")
    @PostMapping("/api/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> reservar(Yo yo, @Valid @RequestBody Peticiones.ClaseId p,
            @RequestHeader(value = "Accept-Language", required = false) String idioma) {
        correos.guardarIdioma(yo.usuarioId(), idioma);
        return reservas.reservar(yo.clienteId(), p.claseId());
    }

    /**
     * @param yo el cliente de la reserva o el admin
     * @param id reserva
     * @param idioma idioma de la app (para el correo)
     * @return mensaje (y quién ha entrado desde la lista de espera)
     */
    @Operation(summary = "Cancelar reserva", description = "Si hay lista de espera, el primero se queda con la plaza")
    @Roles({"cliente", "admin"})
    @PostMapping("/api/reservas/{id}/cancelar")
    public Map<String, Object> cancelar(Yo yo, @PathVariable long id,
            @RequestHeader(value = "Accept-Language", required = false) String idioma) {
        if (yo.esCliente()) correos.guardarIdioma(yo.usuarioId(), idioma);
        return reservas.cancelar(yo, id);
    }

    /**
     * @param yo admin o monitor de la clase
     * @param id reserva
     * @param p confirmada, asistio o no_asistio
     */
    @Operation(summary = "Pasar lista (admin o monitor)")
    @Roles({"admin", "monitor"})
    @RequestMapping(path = "/api/reservas/{id}/estado", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void estado(Yo yo, @PathVariable long id, @Valid @RequestBody Peticiones.Estado p) {
        reservas.cambiarEstado(yo, id, p.estado());
    }

    // ---------------------------------------------------------------- lista de espera

    /**
     * @param yo cliente
     * @return clases en las que espera, con su posición
     */
    @Operation(summary = "Mis listas de espera (cliente)")
    @Roles("cliente")
    @GetMapping("/api/espera")
    public List<Map<String, Object>> espera(Yo yo) {
        return reservas.enEspera(yo.clienteId());
    }

    /**
     * @param yo cliente
     * @param p clase llena
     * @param idioma idioma de la app (es, en, fr, ca o eu)
     * @return posición en la cola
     */
    @Operation(summary = "Apuntarme a la lista de espera (cliente)", description = "Le llega un correo con su posición")
    @Roles("cliente")
    @PostMapping("/api/espera")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> apuntar(Yo yo, @Valid @RequestBody Peticiones.ClaseId p,
            @RequestHeader(value = "Accept-Language", required = false) String idioma) {
        correos.guardarIdioma(yo.usuarioId(), idioma);
        return reservas.apuntarEspera(yo.clienteId(), p.claseId());
    }

    /**
     * @param yo cliente
     * @param claseId clase
     * @param idioma idioma de la app (para el correo)
     */
    @Operation(summary = "Salir de la lista de espera (cliente)")
    @Roles("cliente")
    @DeleteMapping("/api/espera/{claseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void salir(Yo yo, @PathVariable long claseId,
            @RequestHeader(value = "Accept-Language", required = false) String idioma) {
        correos.guardarIdioma(yo.usuarioId(), idioma);
        reservas.salirEspera(yo.clienteId(), claseId);
    }

    // ---------------------------------------------------------------- notificaciones

    /**
     * @param yo usuario
     * @param limite cuántas
     * @return notificaciones y cuántas sin leer
     */
    @Operation(summary = "Mis notificaciones")
    @GetMapping("/api/notificaciones")
    public Map<String, Object> notificaciones(Yo yo, @RequestParam(defaultValue = "50") int limite) {
        return Map.of("noLeidas", avisos.noLeidas(yo.usuarioId()),
                "notificaciones", avisos.lista(yo.usuarioId(), Math.max(1, Math.min(limite, 200))));
    }

    /** @param yo usuario */
    @Operation(summary = "Marcar todas como leídas")
    @PostMapping("/api/notificaciones/leidas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leidas(Yo yo) {
        avisos.marcarLeidas(yo.usuarioId());
    }
}
