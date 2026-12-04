package com.losrizos.api.config;

import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.losrizos.api.seguridad.FiltroToken;
import com.losrizos.api.seguridad.YoResolver;

/**
 * Engancha el filtro del token a las rutas /api y deja llamar a la API desde un navegador (CORS),
 * por si algún día se hace la web otra vez.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** Rutas a las que se puede entrar sin token. */
    public static final String[] PUBLICAS = {
            "/api/auth/login", "/api/auth/registro-nutricionista", "/api/auth/recuperar", "/api/auth/restablecer"};

    private final FiltroToken filtro;
    private final YoResolver yoResolver;

    /**
     * @param filtro comprueba el token
     * @param yoResolver rellena el parámetro Yo
     */
    public WebConfig(FiltroToken filtro, YoResolver yoResolver) {
        this.filtro = filtro;
        this.yoResolver = yoResolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(filtro).addPathPatterns("/api/**").excludePathPatterns(PUBLICAS);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(yoResolver);
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOrigins("*").allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE");
    }
}
