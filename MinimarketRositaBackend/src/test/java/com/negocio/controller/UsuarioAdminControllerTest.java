package com.negocio.controller;

import com.negocio.entidades.AdminLogin;
import com.negocio.repository.AdminLoginRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UsuarioAdminControllerTest {
    private final AdminLoginRepository usuarios = mock(AdminLoginRepository.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();
    private final UsuarioAdminController controller = new UsuarioAdminController(usuarios, passwords, entityManager);
    private final UsernamePasswordAuthenticationToken sesion =
            UsernamePasswordAuthenticationToken.unauthenticated("admin@example.test", "");

    @BeforeEach
    void preparar() {
        when(entityManager.createNativeQuery(anyString())).thenReturn(mock(Query.class));
    }

    @Test
    void creaConIdentidadGeneradaYGuardaLaClaveConBCrypt() {
        when(usuarios.saveAndFlush(any(AdminLogin.class))).thenAnswer(llamada -> {
            AdminLogin cuenta = llamada.getArgument(0);
            assertNull(cuenta.getId());
            assertTrue(passwords.matches("clave-de-prueba", cuenta.getPasswordHash()));
            cuenta.setId(17L);
            return cuenta;
        });
        var respuesta = controller.crear(new UsuarioAdminController.UsuarioRequest(
                " Otra@Example.test ", "clave-de-prueba", true));
        assertEquals(17L, respuesta.id());
        assertEquals("otra@example.test", respuesta.correo());
    }

    @Test
    void consultaActualizaYEliminaOtraCuenta() {
        var cuenta = cuenta(2L, "otra@example.test");
        when(usuarios.findById(2L)).thenReturn(Optional.of(cuenta));
        assertEquals("otra@example.test", controller.consultar(2L).correo());
        assertFalse(controller.actualizar(2L, new UsuarioAdminController.UsuarioRequest(
                "actualizada@example.test", null, false), sesion).activo());
        assertEquals("actualizada@example.test", cuenta.getCorreo());
        controller.eliminar(2L, sesion);
        verify(usuarios).delete(cuenta);
    }

    @Test
    void impideEliminarODesactivarLaCuentaEnUso() {
        when(usuarios.findById(1L)).thenReturn(Optional.of(cuenta(1L, "admin@example.test")));
        assertThrows(ResponseStatusException.class, () -> controller.eliminar(1L, sesion));
        assertThrows(ResponseStatusException.class, () -> controller.actualizar(1L,
                new UsuarioAdminController.UsuarioRequest("admin@example.test", null, false), sesion));
        verify(usuarios, never()).delete(any(AdminLogin.class));
    }

    private AdminLogin cuenta(Long id, String correo) {
        var cuenta = new AdminLogin();
        cuenta.setId(id);
        cuenta.setCorreo(correo);
        return cuenta;
    }
}
