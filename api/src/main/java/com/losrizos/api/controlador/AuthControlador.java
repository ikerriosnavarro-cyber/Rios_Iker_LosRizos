package com.losrizos.api.controlador;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.losrizos.api.dto.Peticiones;
import com.losrizos.api.seguridad.Yo;
import com.losrizos.api.servicio.AuthServicio;
import com.losrizos.api.servicio.UsuarioServicio;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Login, sesión, perfil propio y contraseñas.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "1. Acceso", description = "Login, cerrar sesión, perfil y contraseñas")
public class AuthControlador {

    private final AuthServicio auth;
    private final UsuarioServicio usuarios;

    /**
     * @param auth servicio de acceso
     * @param usuarios para guardar el perfil
     */
    public AuthControlador(AuthServicio auth, UsuarioServicio usuarios) {
        this.auth = auth;
        this.usuarios = usuarios;
    }

    /**
     * @param p correo y contraseña
     * @return token y usuario
     */
    @Operation(summary = "Iniciar sesión", description = "Devuelve el token (JWT) que hay que mandar en la cabecera Authorization: Bearer ...")
    @PostMapping("/login")
    public Map<String, Object> login(@Valid @RequestBody Peticiones.Login p) {
        return auth.login(p);
    }

    /** @param yo usuario que cierra la sesión */
    @Operation(summary = "Cerrar sesión", description = "El token deja de valer aunque no haya caducado")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(Yo yo) {
        auth.logout(yo);
    }

    /**
     * @param yo usuario
     * @return sus datos y los de su ficha
     */
    @Operation(summary = "Mis datos")
    @GetMapping("/yo")
    public Map<String, Object> yo(Yo yo) {
        return auth.usuario(yo.usuarioId());
    }

    /**
     * @param yo usuario
     * @param p datos del perfil
     * @return el perfil guardado
     */
    @Operation(summary = "Guardar mi perfil")
    @PutMapping("/yo")
    public Map<String, Object> guardarPerfil(Yo yo, @Valid @RequestBody Peticiones.Perfil p) {
        return usuarios.guardarPerfil(yo, p);
    }

    /**
     * @param yo usuario
     * @param p contraseña actual y nueva
     */
    @Operation(summary = "Cambiar mi contraseña", description = "Cierra las demás sesiones abiertas")
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarPassword(Yo yo, @Valid @RequestBody Peticiones.CambioPassword p) {
        auth.cambiarPassword(yo, p);
    }

    /**
     * @param p datos del formulario de registro
     * @return el nutricionista creado
     */
    @Operation(summary = "Registro de nutricionista (público)")
    @PostMapping("/registro-nutricionista")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> registro(@Valid @RequestBody Peticiones.RegistroNutri p) {
        return auth.registrarNutricionista(p);
    }

    /**
     * @param p correo
     * @return siempre el mismo mensaje (no se dice si el correo existe)
     */
    @Operation(summary = "Pedir código para recuperar la contraseña (público)")
    @PostMapping("/recuperar")
    public Map<String, Object> recuperar(@Valid @RequestBody Peticiones.Recuperar p) {
        auth.recuperar(p.email());
        return Map.of("mensaje", "Si el correo está registrado, te llegará un código de 6 cifras que vale 30 minutos.");
    }

    /**
     * @param p código y contraseña nueva
     * @return mensaje
     */
    @Operation(summary = "Poner contraseña nueva con el código (público)")
    @PostMapping("/restablecer")
    public Map<String, Object> restablecer(@Valid @RequestBody Peticiones.Restablecer p) {
        auth.restablecer(p);
        return Map.of("mensaje", "Contraseña cambiada. Ya puedes entrar con la nueva.");
    }
}
