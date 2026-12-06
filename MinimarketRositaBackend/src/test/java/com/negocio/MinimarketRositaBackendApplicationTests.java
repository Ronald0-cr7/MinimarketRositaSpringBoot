package com.negocio;

import com.negocio.entidades.Cliente;
import com.negocio.entidades.AdminLogin;
import com.negocio.entidades.Pedido;
import com.negocio.repository.AdminLoginRepository;
import com.negocio.service.ClienteService;
import com.negocio.service.LimpiezaReservasService;
import com.negocio.service.PedidoService;
import com.negocio.service.PagoManualService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:postgresql://127.0.0.1:1/rosita_test",
    "spring.datasource.username=rosita_test",
    "spring.datasource.password=rosita_test",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false",
    "supabase.url=https://example.invalid",
    "supabase.service-key=test",
    "MP_ACCESS_TOKEN=",
    "MP_WEBHOOK_SECRET="
})
@AutoConfigureMockMvc
class MinimarketRositaBackendApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder passwords;
    @MockitoBean LimpiezaReservasService limpieza;
    @MockitoBean ClienteService clientes;
    @MockitoBean PedidoService pedidos;
    @MockitoBean PagoManualService pagos;
    @MockitoBean AdminLoginRepository administradores;

    @Test
    void administradorConfirmaPedidoYUnaCuentaDesactivadaPierdeAcceso() throws Exception {
        var admin = new AdminLogin();
        admin.setId(1L);
        admin.setCorreo("admin@example.test");
        admin.setPasswordHash(passwords.encode("clave-de-prueba"));
        when(administradores.findByCorreoIgnoreCaseAndActivoTrue(admin.getCorreo())).thenReturn(Optional.of(admin));
        var pedido = new Pedido();
        pedido.setId(UUID.randomUUID());
        pedido.setEstado("Confirmado");
        when(pedidos.confirmarPedido(pedido.getId())).thenReturn(pedido);

        var sesion = new MockHttpSession();
        var csrf = csrf(sesion);
        mvc.perform(post("/api/auth/admin/login").session(sesion).header(csrf.nombre(), csrf.token())
                .contentType("application/json").content("""
                    {"correo":"admin@example.test","password":"clave-de-prueba"}
                    """)).andExpect(status().isOk());
        var actualizado = csrf(sesion);
        mvc.perform(patch("/api/pedidos/{id}/confirmar", pedido.getId()).session(sesion)
                .header(actualizado.nombre(), actualizado.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("Confirmado"));

        when(pedidos.cancelarPedido(pedido.getId())).thenThrow(new ResponseStatusException(
                HttpStatus.CONFLICT, "No existe un descuento de stock verificable"));
        mvc.perform(patch("/api/pedidos/{id}/cancelar", pedido.getId()).session(sesion)
                .header(actualizado.nombre(), actualizado.token()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No existe un descuento de stock verificable"));

        when(administradores.findByCorreoIgnoreCaseAndActivoTrue(admin.getCorreo())).thenReturn(Optional.empty());
        mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isForbidden());
    }

    @Test
    void clienteConsultaSuPedidoYCierraSesionConCsrf() throws Exception {
        var cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setNombres("Ana");
        cliente.setTelefono("987654321");
        when(clientes.autenticar(any())).thenReturn(cliente);
        when(clientes.activo(cliente.getId())).thenReturn(cliente);

        var propio = new Pedido();
        propio.setId(UUID.randomUUID());
        propio.setCuentaClienteId(cliente.getId());
        when(pedidos.buscarPedido(propio.getId())).thenReturn(propio);
        when(pedidos.listarDetalles(propio.getId())).thenReturn(List.of());

        var ajeno = new Pedido();
        ajeno.setId(UUID.randomUUID());
        ajeno.setCuentaClienteId(UUID.randomUUID());
        when(pedidos.buscarPedido(ajeno.getId())).thenReturn(ajeno);

        var sesion = new MockHttpSession();
        String credenciales = """
                {"correo":"cliente@example.test","password":"clave-de-prueba"}
                """;
        mvc.perform(post("/api/clientes/login").session(sesion).contentType("application/json").content(credenciales))
                .andExpect(status().isForbidden());
        var csrf = csrf(sesion);
        mvc.perform(post("/api/clientes/login").session(sesion).header(csrf.nombre(), csrf.token())
                .contentType("application/json").content(credenciales)).andExpect(status().isOk());
        mvc.perform(get("/api/clientes/me").session(sesion))
                .andExpect(status().isOk()).andExpect(jsonPath("$.telefono").value("987654321"));
        mvc.perform(get("/api/clientes/pedidos/{id}/detalles", propio.getId()).session(sesion))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/clientes/pedidos/{id}/detalles", ajeno.getId()).session(sesion))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/usuarios").session(sesion)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(sesion)).andExpect(status().isForbidden());
        var actualizado = csrf(sesion);
        mvc.perform(post("/api/auth/logout").session(sesion).header(actualizado.nombre(), actualizado.token()))
                .andExpect(status().isOk());
        mvc.perform(get("/api/clientes/me")).andExpect(status().isForbidden());
    }

    @Test
    void invitadoRegistraPedidoSinCuentaConCsrfYConsumeLaReserva() throws Exception {
        var sesion = new MockHttpSession();
        var carritoId = UUID.randomUUID();
        sesion.setAttribute("carritoId", carritoId);
        sesion.setAttribute("carritoVencimiento", OffsetDateTime.now().plusMinutes(7));
        var pedido = new Pedido();
        pedido.setId(UUID.randomUUID());
        when(pedidos.registrarDesdeCarrito(any(), eq(carritoId), isNull())).thenReturn(pedido);
        var csrf = csrf(sesion);
        mvc.perform(post("/api/carrito/pedido").session(sesion).contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/carrito/pedido").session(sesion).header(csrf.nombre(), csrf.token())
                .contentType("application/json").content("{}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(pedido.getId().toString()));
        mvc.perform(post("/api/carrito/pedido").session(sesion).header(csrf.nombre(), csrf.token())
                .contentType("application/json").content("{}")).andExpect(status().isConflict());
        mvc.perform(get("/api/clientes/pedidos").session(sesion)).andExpect(status().isForbidden());
        verify(pedidos).registrarDesdeCarrito(any(), eq(carritoId), isNull());
    }

    @Test
    void comprobanteInvitadoRequiereLaSesionDelPedidoYCsrf() throws Exception {
        var sesion = new MockHttpSession();
        var carritoId = UUID.randomUUID();
        sesion.setAttribute("carritoId", carritoId);
        sesion.setAttribute("carritoVencimiento", OffsetDateTime.now().plusMinutes(7));
        var pedido = new Pedido();
        pedido.setId(UUID.randomUUID());
        pedido.setMetodoPago("YAPE_QR");
        when(pedidos.registrarDesdeCarrito(any(), eq(carritoId), isNull())).thenReturn(pedido);
        when(pagos.estado(pedido.getId(), null)).thenReturn(Map.of("estado", "Pendiente"));
        var destino = UUID.randomUUID();
        var imagen = new MockMultipartFile("comprobante", "pago.png", "image/png", new byte[]{1});

        var csrf = csrf(sesion);
        mvc.perform(post("/api/carrito/pedido").session(sesion).header(csrf.nombre(), csrf.token())
                .contentType("application/json").content("""
                        {"metodoPago":"YAPE_QR"}
                        """)).andExpect(status().isCreated());
        mvc.perform(multipart("/api/pagos-manuales/{id}", pedido.getId()).file(imagen).session(sesion))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/pagos-manuales/{id}", pedido.getId()).file(imagen)
                .session(sesion).header(csrf.nombre(), csrf.token())
                .param("destinoId", destino.toString()).param("monto", "1.00").param("operacion", "123456"))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/pagos-manuales/{id}", pedido.getId()).session(sesion)).andExpect(status().isOk());
        mvc.perform(get("/api/pagos-manuales/{id}", pedido.getId())).andExpect(status().isForbidden());
        mvc.perform(get("/api/pagos-manuales/{id}", UUID.randomUUID()).session(sesion)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/pagos-manuales/{id}/comprobante", UUID.randomUUID()).session(sesion))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/pagos/{id}", pedido.getId()).session(sesion).header(csrf.nombre(), csrf.token()))
                .andExpect(status().isForbidden());
        verify(pagos).registrar(eq(pedido.getId()), isNull(), eq(destino), eq("123456"), eq(new BigDecimal("1.00")), any());
    }

    @Test
    void sirveLaTiendaEmpaquetadaYProtegeLaApiAdministrativa() throws Exception {
        mvc.perform(get("/index.html")).andExpect(status().isOk());
        mvc.perform(get("/vistas/tienda/resultado-pago.html")).andExpect(status().isOk());
        mvc.perform(get("/js/api/api.js")).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios")).andExpect(status().isForbidden());
    }

    @Test
    void corsPermiteLasOperacionesAdministrativasDesdeElFrontendLocal() throws Exception {
        mvc.perform(options("/api/pedidos/123/confirmar")
                .header("Origin", "http://127.0.0.1:5500")
                .header("Access-Control-Request-Method", "PATCH")
                .header("Access-Control-Request-Headers", "Content-Type,X-CSRF-TOKEN"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:5500"));
    }

    private Csrf csrf(MockHttpSession sesion) throws Exception {
        var respuesta = mvc.perform(get("/api/auth/csrf").session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse();
        var datos = json.readTree(respuesta.getContentAsByteArray());
        return new Csrf(datos.get("headerName").asString(), datos.get("token").asString());
    }

    private record Csrf(String nombre, String token) {}
}
