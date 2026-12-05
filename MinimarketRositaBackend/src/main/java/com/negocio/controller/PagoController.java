package com.negocio.controller;

import com.negocio.service.PagoService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/pagos")
public class PagoController {
    private final PagoService pagos;

    public PagoController(PagoService pagos) {
        this.pagos = pagos;
    }

    @PostMapping("/{pedidoId}")
    public Map<String, Object> iniciar(@PathVariable UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        var acceso = acceso(pedidoId, autenticacion, solicitud);
        return pagos.iniciar(pedidoId, acceso.cliente(), acceso.correoInvitado());
    }

    @GetMapping("/{pedidoId}")
    public Map<String, Object> estado(@PathVariable UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        return pagos.estado(pedidoId, acceso(pedidoId, autenticacion, solicitud).cliente());
    }

    @GetMapping("/{pedidoId}/pedido")
    public Map<String, Object> pedido(@PathVariable UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        return pagos.resumenPedido(pedidoId, acceso(pedidoId, autenticacion, solicitud).cliente());
    }

    static String claveInvitado(UUID pedidoId) {
        return "pagoInvitado:" + pedidoId;
    }

    private Acceso acceso(UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        var sesion = solicitud.getSession(false);
        if (sesion != null && sesion.getAttribute(claveInvitado(pedidoId)) instanceof String correo) {
            return new Acceso(null, correo);
        }
        if (autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(autoridad -> "ROLE_CLIENTE".equals(autoridad.getAuthority()))) {
            return new Acceso(UUID.fromString(autenticacion.getName()), null);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Abre el pago desde el navegador donde registraste el pedido");
    }

    private record Acceso(UUID cliente, String correoInvitado) {}
}
