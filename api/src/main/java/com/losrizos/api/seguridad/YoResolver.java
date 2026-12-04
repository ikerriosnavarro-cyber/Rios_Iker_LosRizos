package com.losrizos.api.seguridad;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.losrizos.api.error.ErrorApi;

/**
 * Hace que los controladores puedan recibir un parámetro {@link Yo} y Spring lo rellene
 * con el usuario que ha dejado {@link FiltroToken}.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Component
public class YoResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter p) {
        return p.getParameterType().equals(Yo.class);
    }

    @Override
    public Object resolveArgument(MethodParameter p, ModelAndViewContainer m, NativeWebRequest req, WebDataBinderFactory f) {
        Object yo = req.getAttribute(Yo.ATRIBUTO, RequestAttributes.SCOPE_REQUEST);
        if (yo == null) throw ErrorApi.sinSesion("Inicia sesión primero.");
        return yo;
    }
}
