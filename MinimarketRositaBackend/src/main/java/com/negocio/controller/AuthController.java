
package com.negocio.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.security.web.context.SecurityContextRepository;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;

import org.springframework.web.bind.annotation.*;

import com.negocio.dto.LoginRequest;
import com.negocio.dto.LoginResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;

    private final SecurityContextRepository contextRepository;

    private final CsrfTokenRepository csrfTokenRepository;

    // ==========================================
    // CONSTRUCTOR
    // ==========================================

    public AuthController(
            AuthenticationManager authenticationManager,
            SecurityContextRepository contextRepository,
            CsrfTokenRepository csrfTokenRepository) {

        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.csrfTokenRepository = csrfTokenRepository;
    }

    // ==========================================
    // OBTENER TOKEN CSRF
    // ==========================================

    @GetMapping("/csrf")
    public CsrfToken obtenerCsrf(CsrfToken token) {

        return token;
    }

    // ==========================================
    // INICIO DE SESION ADMINISTRATIVA
    // ==========================================

    @PostMapping("/admin/login")
    public ResponseEntity<LoginResponse> loginAdmin(

            @RequestBody LoginRequest datos,
            HttpServletRequest request,
            HttpServletResponse response) {

        // Validar datos recibidos

        if (datos.getCorreo() == null ||
            datos.getCorreo().isBlank() ||
            datos.getPassword() == null ||
            datos.getPassword().isBlank()) {

            return ResponseEntity.badRequest().body(

                new LoginResponse(
                    false,
                    "Ingrese correo y contraseña",
                    null,
                    null
                )
            );
        }

        try {

            // Autenticar credenciales

            Authentication autenticacion =
                authenticationManager.authenticate(

                    new UsernamePasswordAuthenticationToken(
                        datos.getCorreo().trim(),
                        datos.getPassword()
                    )
                );

            // Crear o renovar identificador de sesion

            request.getSession(true);
            request.changeSessionId();

            // Invalidar token CSRF anterior

            csrfTokenRepository.saveToken(
                null,
                request,
                response
            );

            // Crear contexto de seguridad

            SecurityContext contexto =
                SecurityContextHolder.createEmptyContext();

            contexto.setAuthentication(autenticacion);

            SecurityContextHolder.setContext(contexto);

            // Guardar autenticacion en la sesion

            contextRepository.saveContext(
                contexto,
                request,
                response
            );

            // Respuesta exitosa

            return ResponseEntity.ok(

                new LoginResponse(
                    true,
                    "Inicio de sesión exitoso",
                    autenticacion.getName(),
                    "ADMIN"
                )
            );

        } catch (AuthenticationException e) {

            // Credenciales incorrectas

            return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(

                    new LoginResponse(
                        false,
                        "Credenciales incorrectas",
                        null,
                        null
                    )
                );
        }
    }

    // ==========================================
    // CONSULTAR SESION ACTUAL
    // ==========================================

    @GetMapping("/admin/me")
    public ResponseEntity<LoginResponse> consultarSesion(
            Authentication autenticacion) {

        return ResponseEntity.ok(

            new LoginResponse(
                true,
                "Sesión activa",
                autenticacion.getName(),
                "ADMIN"
            )
        );
    }
}
