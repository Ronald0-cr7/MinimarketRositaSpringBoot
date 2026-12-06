
package com.negocio.security;

import java.util.List;
import com.negocio.repository.AdminLoginRepository;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import jakarta.servlet.DispatcherType;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // ==========================================
    // CODIFICADOR DE CONTRASENAS
    // ==========================================

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    // ==========================================
    // REPOSITORIO DE CONTEXTO DE SEGURIDAD
    // ==========================================

    @Bean
    public SecurityContextRepository securityContextRepository() {

        return new HttpSessionSecurityContextRepository();
    }

    // ==========================================
    // REPOSITORIO DE TOKEN CSRF
    // ==========================================

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {

        return new HttpSessionCsrfTokenRepository();
    }

    // ==========================================
    // CONFIGURACION CORS
    // ==========================================

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(List.of(
            "http://localhost:3000",
            "http://127.0.0.1:3000",
            "http://localhost:5500",
            "http://127.0.0.1:5500"
        ));

        config.setAllowedMethods(List.of(
        	    "GET",
        	    "POST",
        	    "PUT",
        	    "PATCH",
        	    "DELETE",
        	    "OPTIONS"
        	));

        config.setAllowedHeaders(List.of(
            "Content-Type",
            "X-CSRF-TOKEN"
        ));

        config.setAllowCredentials(true);

        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", config);

        return source;
    }

    // ==========================================
    // PROVEEDOR DE AUTENTICACION
    // ==========================================

    @Bean
    public DaoAuthenticationProvider adminAuthenticationProvider(
            AdminUserDetailsService adminUserDetailsService,
            PasswordEncoder passwordEncoder) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(
                    adminUserDetailsService
                );

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    // ==========================================
    // ADMINISTRADOR DE AUTENTICACION
    // ==========================================

    @Bean
    public AuthenticationManager authenticationManager(
            DaoAuthenticationProvider adminAuthenticationProvider) {

        return new ProviderManager(
            adminAuthenticationProvider
        );
    }

    // ==========================================
    // CONFIGURACION DE SEGURIDAD HTTP
    // ==========================================

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthenticationManager authenticationManager,
            SecurityContextRepository securityContextRepository,
            CsrfTokenRepository csrfTokenRepository,
            CorsConfigurationSource corsConfigurationSource,
            AdminLoginRepository administradores)
            throws Exception {

        AuthorizationManager<RequestAuthorizationContext> adminActivo =
                (sesion, contexto) -> {
                    var usuario = sesion.get();
                    boolean activo = usuario != null && usuario.isAuthenticated()
                            && usuario.getPrincipal() instanceof AdminUserDetailsService.AdministradorAutenticado admin
                            && administradores.findByCorreoIgnoreCaseAndActivoTrue(admin.getUsername())
                                    .filter(registro -> registro.getId().equals(admin.id())).isPresent();
                    return new AuthorizationDecision(activo);
                };

        http

            .authenticationManager(authenticationManager)

            // Configuracion CORS explicita
            .cors(cors -> cors
                .configurationSource(corsConfigurationSource)
            )

            // Contexto de seguridad mediante sesiones
            .securityContext(context -> context
            	    .requireExplicitSave(true)
            	    .securityContextRepository(securityContextRepository)
            	)
            .sessionManagement(session -> session
            	    .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            	)

            // Proteccion CSRF
            .csrf(csrf -> csrf
                .csrfTokenRepository(
                    csrfTokenRepository
                ).ignoringRequestMatchers("/api/webhook/mercadopago")
            )

            // ======================================
            // CIERRE DE SESION
            // ======================================

            .logout(logout -> logout

                .logoutUrl("/api/auth/logout")

                .invalidateHttpSession(true)

                .clearAuthentication(true)

                .deleteCookies("JSESSIONID")

                .logoutSuccessHandler(
                    (request, response, authentication) -> {
                        response.setStatus(200);
                    }
                )
            )

            // ======================================
            // PERMISOS DE ACCESO
            // ======================================

            .authorizeHttpRequests(auth -> auth
            		
            		.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/vistas/**", "/estilos/**", "/js/**", "/recursos/**").permitAll()
                .requestMatchers(HttpMethod.HEAD, "/", "/index.html", "/vistas/**", "/estilos/**", "/js/**", "/recursos/**").permitAll()
                // Obtener token CSRF
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/csrf"
                ).permitAll()

                // Inicio de sesion administrativa
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/admin/login"
                ).permitAll()

                 .requestMatchers(HttpMethod.POST, "/api/clientes/registro", "/api/clientes/login").permitAll()
                .requestMatchers("/api/clientes/**").hasRole("CLIENTE")
                // Categorias publicas
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/categorias/activas"
                ).permitAll()

                // Catalogo publico
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/productos/catalogo",
                    "/api/productos/categoria/**",
                    "/api/productos/buscar"
                ).permitAll()

                // Imagenes publicas
                .requestMatchers(
                    HttpMethod.GET,
                    "/imagenProducto"
                ).permitAll()

                // Consultar sesion administrativa
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/auth/admin/me"
                ).access(adminActivo)

                
             // CARRITO PUBLICO

                .requestMatchers(
                    "/api/carrito",
                    "/api/carrito/**"
                ).permitAll()

                // ENDPOINTS ADMINISTRATIVOS

                .requestMatchers(
                    "/api/productos",
                    "/api/productos/**",
                    "/api/categorias",
                    "/api/categorias/**",
                    "/api/ventas",
                    "/api/ventas/**",
                    "/api/pedidos",
                    "/api/pedidos/**",
                    "/api/usuarios",
                    "/api/usuarios/**"
                ).access(adminActivo)

                // BLOQUEAR LAS DEMAS RUTAS

                .requestMatchers(HttpMethod.GET, "/api/tienda").permitAll()
                .requestMatchers("/api/tienda", "/api/tienda/**").access(adminActivo)
                .requestMatchers(HttpMethod.POST, "/api/webhook/mercadopago").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/pagos/*", "/api/pagos/*/pedido").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/pagos-manuales/metodos", "/api/pagos-manuales/*",
                        "/api/pagos-manuales/*/qr/*").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/pagos-manuales/*").permitAll()
                .requestMatchers("/api/admin/pagos-manuales", "/api/admin/pagos-manuales/**").access(adminActivo)
                .anyRequest().denyAll()
                
                
            );

        return http.build();
    }
}
