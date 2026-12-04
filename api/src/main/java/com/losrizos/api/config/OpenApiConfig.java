package com.losrizos.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * Datos que salen arriba en Swagger (/swagger-ui.html) y el botón "Authorize"
 * para pegar el token y probar los endpoints desde el navegador.
 *
 * @author Iker Ríos Navarro
 * @version 1.0
 */
@Configuration
public class OpenApiConfig {

    /** @return la descripción de la API para Swagger */
    @Bean
    public OpenAPI documentacion() {
        return new OpenAPI()
                .info(new Info().title("API de Los Rizos Fit Hub").version("1.0.0")
                        .description("Base de datos compartida de la app Los Rizos Fit Hub (TFG de Iker Ríos Navarro). "
                                + "Primero haz POST /api/auth/login, copia el token y pégalo en Authorize."))
                .components(new Components().addSecuritySchemes("token",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("token"));
    }
}
