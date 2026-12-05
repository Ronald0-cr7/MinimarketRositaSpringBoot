
package com.negocio.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Override
    public void addCorsMappings(CorsRegistry registry) {

        registry.addMapping("/api/**")

            // Direcciones permitidas del frontend

            .allowedOrigins(
                "http://localhost:5500",
                "http://127.0.0.1:5500",
                "http://localhost:3000",
                "http://127.0.0.1:3000"
            )

            // Metodos HTTP permitidos

            .allowedMethods(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
            )

            // Cabeceras permitidas

            .allowedHeaders(
                "Content-Type",
                "X-CSRF-TOKEN"
            )

            // Permitir cookies de sesion

            .allowCredentials(true)

            .maxAge(3600);
    }
}
