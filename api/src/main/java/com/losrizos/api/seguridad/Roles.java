package com.losrizos.api.seguridad;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Se pone encima de un método (o de un controlador entero) para decir qué roles pueden usarlo.
 * Ejemplo: {@code @Roles({"admin"})}. Si no se pone, vale cualquier usuario con sesión.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Roles {
    /** @return roles permitidos: admin, monitor, cliente o nutricionista */
    String[] value();
}
