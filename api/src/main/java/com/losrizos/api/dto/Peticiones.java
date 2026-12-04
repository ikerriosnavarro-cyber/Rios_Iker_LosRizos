package com.losrizos.api.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos que el móvil manda en el cuerpo (JSON) de las peticiones.
 * Las reglas son las mismas que Validacion.java en la app, así aunque alguien
 * llame a la API sin la app no puede guardar datos mal.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
public final class Peticiones {

    /** Letras, espacios, guiones y apóstrofos (nombres y apellidos). */
    public static final String LETRAS = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñÀÈÒÏàèòïçÇ' -]+$";
    /** Correo con un formato normal. */
    public static final String EMAIL = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$";
    /** Teléfono español de 9 cifras. */
    public static final String TELEFONO = "^([6-9][0-9]{8})?$";
    /** Mínimo 6 caracteres, una mayúscula y un número. */
    public static final String PASSWORD = "^(?=.*[A-ZÁÉÍÓÚÑ])(?=.*[0-9]).{6,}$";

    private Peticiones() {
    }

    /**
     * Inicio de sesión.
     * @param email correo
     * @param password contraseña
     */
    public record Login(@NotBlank String email, @NotBlank String password) {
    }

    /**
     * Alta o edición de un cliente o monitor (lo hace el administrador).
     * En la edición la contraseña puede ir vacía y entonces no se cambia.
     *
     * @param nombre nombre
     * @param apellidos apellidos
     * @param email correo
     * @param telefono teléfono (puede ir vacío)
     * @param password contraseña (obligatoria solo al crear)
     * @param estado activo o inactivo
     * @param fechaNacimiento solo clientes
     * @param fechaAlta solo clientes (si no viene, hoy)
     * @param especialidad solo monitores
     * @param descripcion solo monitores
     * @param horario solo monitores
     */
    public record Usuario(
            @NotBlank @Size(min = 2, max = 40) @Pattern(regexp = LETRAS, message = "solo puede tener letras") String nombre,
            @NotBlank @Size(min = 2, max = 60) @Pattern(regexp = LETRAS, message = "solo puede tener letras") String apellidos,
            @NotBlank @Pattern(regexp = EMAIL, message = "no es un correo válido") String email,
            @Pattern(regexp = TELEFONO, message = "tiene que tener 9 cifras y empezar por 6, 7, 8 o 9") String telefono,
            @Pattern(regexp = "^$|" + PASSWORD, message = "mínimo 6 caracteres, una mayúscula y un número") String password,
            @Pattern(regexp = "^(activo|inactivo)?$", message = "tiene que ser activo o inactivo") String estado,
            LocalDate fechaNacimiento, LocalDate fechaAlta,
            @Size(max = 80) String especialidad, @Size(max = 500) String descripcion, @Size(max = 80) String horario) {
    }

    /**
     * Registro público de un nutricionista.
     * @param nombre nombre
     * @param apellidos apellidos
     * @param email correo
     * @param telefono teléfono
     * @param password contraseña
     * @param colegiado número de colegiado
     * @param especialidad especialidad
     * @param presentacion texto de presentación
     */
    public record RegistroNutri(
            @NotBlank @Size(min = 2, max = 40) @Pattern(regexp = LETRAS, message = "solo puede tener letras") String nombre,
            @NotBlank @Size(min = 2, max = 60) @Pattern(regexp = LETRAS, message = "solo puede tener letras") String apellidos,
            @NotBlank @Pattern(regexp = EMAIL, message = "no es un correo válido") String email,
            @Pattern(regexp = TELEFONO, message = "tiene que tener 9 cifras y empezar por 6, 7, 8 o 9") String telefono,
            @NotBlank @Pattern(regexp = PASSWORD, message = "mínimo 6 caracteres, una mayúscula y un número") String password,
            @NotBlank @Size(min = 3, max = 20) String colegiado,
            @NotBlank @Size(min = 3, max = 80) String especialidad,
            @Size(max = 500) String presentacion) {
    }

    /**
     * Pedir el código para recuperar la contraseña.
     * @param email correo de la cuenta
     */
    public record Recuperar(@NotBlank String email) {
    }

    /**
     * Poner contraseña nueva con el código del correo.
     * @param codigo código de 6 cifras
     * @param password contraseña nueva
     */
    public record Restablecer(@NotBlank String codigo,
            @NotBlank @Pattern(regexp = PASSWORD, message = "mínimo 6 caracteres, una mayúscula y un número") String password) {
    }

    /**
     * Cambiar la contraseña desde el perfil.
     * @param actual contraseña de ahora
     * @param nueva contraseña nueva
     */
    public record CambioPassword(@NotBlank String actual,
            @NotBlank @Pattern(regexp = PASSWORD, message = "mínimo 6 caracteres, una mayúscula y un número") String nueva) {
    }

    /**
     * Datos del propio perfil. Los campos de otros roles se ignoran.
     * @param nombre nombre
     * @param apellidos apellidos
     * @param email correo
     * @param telefono teléfono
     * @param fechaNacimiento cliente
     * @param especialidad monitor y nutricionista
     * @param descripcion monitor
     * @param horario monitor
     * @param colegiado nutricionista
     * @param presentacion nutricionista
     */
    public record Perfil(
            @NotBlank @Size(min = 2, max = 40) @Pattern(regexp = LETRAS, message = "solo puede tener letras") String nombre,
            @NotBlank @Size(min = 2, max = 60) @Pattern(regexp = LETRAS, message = "solo puede tener letras") String apellidos,
            @NotBlank @Pattern(regexp = EMAIL, message = "no es un correo válido") String email,
            @Pattern(regexp = TELEFONO, message = "tiene que tener 9 cifras y empezar por 6, 7, 8 o 9") String telefono,
            LocalDate fechaNacimiento, @Size(max = 80) String especialidad, @Size(max = 500) String descripcion,
            @Size(max = 80) String horario, @Size(max = 20) String colegiado, @Size(max = 500) String presentacion) {
    }

    /**
     * Actividad del catálogo.
     * @param nombre nombre
     * @param descripcion descripción
     * @param duracion minutos (15 a 180)
     * @param capacidadMaxima plazas (1 a 60)
     * @param nivel Principiante, Intermedio o Avanzado
     * @param imagen nombre de la imagen en la app
     * @param estado activo o inactivo
     */
    public record Actividad(@NotBlank @Size(min = 3, max = 40) String nombre, @Size(max = 300) String descripcion,
            @NotNull @Min(15) @Max(180) Integer duracion, @NotNull @Min(1) @Max(60) Integer capacidadMaxima,
            @NotBlank @Pattern(regexp = "^(Principiante|Intermedio|Avanzado)$", message = "tiene que ser Principiante, Intermedio o Avanzado") String nivel,
            @Size(max = 40) String imagen,
            @Pattern(regexp = "^(activo|inactivo)?$", message = "tiene que ser activo o inactivo") String estado) {
    }

    /**
     * Sala del centro.
     * @param nombre nombre (como en la app: letras y como mucho un número al final)
     * @param capacidad plazas (1 a 80)
     * @param ubicacion dónde está
     * @param equipamiento material
     * @param estado activo o inactivo
     */
    public record Sala(
            @NotBlank @Size(min = 3, max = 30) @Pattern(regexp = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ][A-Za-zÁÉÍÓÚÜÑáéíóúüñ ]*([0-9]{1,2})?$",
                    message = "solo letras y como mucho un número al final") String nombre,
            @NotNull @Min(1) @Max(80) Integer capacidad, @Size(max = 80) String ubicacion, @Size(max = 300) String equipamiento,
            @Pattern(regexp = "^(activo|inactivo)?$", message = "tiene que ser activo o inactivo") String estado) {
    }

    /**
     * Clase del horario semanal. La hora de fin la calcula la API con la duración de la actividad.
     * @param actividadId actividad
     * @param monitorId monitor
     * @param salaId sala
     * @param diaSemana 1 = lunes ... 7 = domingo
     * @param horaInicio hora "HH:mm"
     * @param capacidad plazas
     */
    public record Clase(@NotNull Long actividadId, @NotNull Long monitorId, @NotNull Long salaId,
            @NotNull @Min(1) @Max(7) Integer diaSemana, @NotNull LocalTime horaInicio, @NotNull @Min(1) @Max(80) Integer capacidad) {
    }

    /**
     * Reservar o apuntarse a la lista de espera.
     * @param claseId clase
     */
    public record ClaseId(@NotNull Long claseId) {
    }

    /**
     * Cambiar un estado (reserva, usuario...).
     * @param estado estado nuevo
     */
    public record Estado(@NotBlank String estado) {
    }

    /**
     * Premio del catálogo.
     * @param nombre nombre
     * @param descripcion descripción
     * @param puntos puntos que cuesta
     * @param activa si se puede canjear
     */
    public record Recompensa(@NotBlank @Size(min = 3, max = 60) String nombre, @Size(max = 300) String descripcion,
            @NotNull @Min(1) @Max(100000) Integer puntos, Boolean activa) {
    }

    /**
     * Pedir un nutricionista (cliente) o asignarlo directamente.
     * @param nutricionistaId nutricionista
     */
    public record Vinculo(@NotNull Long nutricionistaId) {
    }

    /**
     * El administrador vincula un cliente con un nutricionista.
     * @param clienteId cliente
     * @param nutricionistaId nutricionista
     */
    public record VinculoAdmin(@NotNull Long clienteId, @NotNull Long nutricionistaId) {
    }

    /**
     * Dieta.
     * @param nombre nombre
     * @param objetivo objetivo
     * @param observaciones observaciones
     * @param estado activa o archivada
     */
    public record Dieta(@NotBlank @Size(min = 3, max = 60) String nombre, @Size(max = 200) String objetivo,
            @Size(max = 500) String observaciones,
            @Pattern(regexp = "^(activa|archivada)?$", message = "tiene que ser activa o archivada") String estado) {
    }

    /**
     * Comida de una dieta.
     * @param diaSemana 1 a 7
     * @param momento Desayuno, Media mañana, Comida, Merienda o Cena
     * @param alimentos qué se come
     * @param cantidades cuánto
     * @param indicaciones notas
     */
    public record Comida(@NotNull @Min(1) @Max(7) Integer diaSemana,
            @NotBlank @Pattern(regexp = "^(Desayuno|Media mañana|Comida|Merienda|Cena)$", message = "momento no válido") String momento,
            @NotBlank @Size(min = 3, max = 200) String alimentos, @Size(max = 200) String cantidades, @Size(max = 300) String indicaciones) {
    }

    /**
     * Asignar una dieta a un cliente.
     * @param clienteId cliente
     * @param dietaId dieta
     */
    public record Asignar(@NotNull Long clienteId, @NotNull Long dietaId) {
    }

    /**
     * Marcar una comida del plan como hecha o no.
     * @param comidaId comida de la dieta
     * @param fecha día
     * @param cumplida true o false
     */
    public record Cumplimiento(@NotNull Long comidaId, @NotNull LocalDate fecha, @NotNull Boolean cumplida) {
    }

    /**
     * Anotación del diario de comidas.
     * @param fecha día
     * @param momento momento del día (también "Otro")
     * @param alimentos qué ha comido
     * @param cantidades cuánto
     * @param comentario comentario
     */
    public record Diario(@NotNull LocalDate fecha,
            @NotBlank @Pattern(regexp = "^(Desayuno|Media mañana|Comida|Merienda|Cena|Otro)$", message = "momento no válido") String momento,
            @NotBlank @Size(min = 2, max = 200) String alimentos, @Size(max = 200) String cantidades, @Size(max = 300) String comentario) {
    }

    /**
     * Comentario de seguimiento del nutricionista.
     * @param clienteId cliente
     * @param comentario texto
     */
    public record Seguimiento(@NotNull Long clienteId, @NotBlank @Size(min = 3, max = 1000) String comentario) {
    }
}
