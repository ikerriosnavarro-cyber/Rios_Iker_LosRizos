package com.losrizos.api.error;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Convierte cualquier error en un JSON sencillo, siempre con la misma forma:
 * <pre>{"estado":409,"error":"Conflict","mensaje":"La clase está completa","campos":{...}}</pre>
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger LOG = LoggerFactory.getLogger(ManejadorErrores.class);

    private ResponseEntity<Map<String, Object>> respuesta(HttpStatus estado, String mensaje, Map<String, String> campos) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("estado", estado.value());
        cuerpo.put("error", estado.getReasonPhrase());
        cuerpo.put("mensaje", mensaje);
        if (campos != null && !campos.isEmpty()) cuerpo.put("campos", campos);
        cuerpo.put("fecha", LocalDateTime.now().withNano(0).toString());
        return ResponseEntity.status(estado).body(cuerpo);
    }

    /** Errores que lanza la propia API. @param e error @return JSON */
    @ExceptionHandler(ErrorApi.class)
    public ResponseEntity<Map<String, Object>> errorApi(ErrorApi e) {
        return respuesta(e.getEstado(), e.getMessage(), null);
    }

    /** Fallos de @Valid: se dice qué campo está mal. @param e error @return JSON */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validacion(MethodArgumentNotValidException e) {
        Map<String, String> campos = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors().forEach(f -> campos.putIfAbsent(f.getField(), f.getDefaultMessage()));
        return respuesta(HttpStatus.BAD_REQUEST, "Revisa los campos marcados.", campos);
    }

    /** JSON mal escrito o con un tipo que no toca. @param e error @return JSON */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> malFormado(Exception e) {
        return respuesta(HttpStatus.BAD_REQUEST, "La petición no tiene el formato correcto.", null);
    }

    /** La base de datos rechaza el dato (CHECK, UNIQUE, FK). @param e error @return JSON */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> integridad(DataIntegrityViolationException e) {
        LOG.warn("Restricción de la base de datos: {}", e.getMostSpecificCause().getMessage());
        return respuesta(HttpStatus.CONFLICT, "Los datos chocan con otros que ya existen.", null);
    }

    /** Ruta que no existe. @param e error @return JSON */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(NoResourceFoundException e) {
        return respuesta(HttpStatus.NOT_FOUND, "Esa dirección no existe en la API.", null);
    }

    /** Cualquier otro fallo: se apunta en el log y no se enseñan detalles. @param e error @return JSON */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> otro(Exception e) {
        LOG.error("Error inesperado", e);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Ha fallado algo en el servidor. Inténtalo otra vez.", null);
    }
}
