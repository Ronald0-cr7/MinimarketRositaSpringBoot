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

    @GetMapping("/{pedidoId}")
    public Map<String, Object> estado(@PathVariable UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        return pagos.estado(pedidoId, clienteParaPago(pedidoId, autenticacion, solicitud));
    }

    @GetMapping("/{pedidoId}/pedido")
    public Map<String, Object> pedido(@PathVariable UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        return pagos.resumenPedido(pedidoId, clienteParaPago(pedidoId, autenticacion, solicitud));
    }

    static String claveInvitado(UUID pedidoId) {
        return "pagoInvitado:" + pedidoId;
    }

    static UUID clienteParaPago(UUID pedidoId, Authentication autenticacion, HttpServletRequest solicitud) {
        var sesion = solicitud.getSession(false);
        if (sesion != null && (Boolean.TRUE.equals(sesion.getAttribute(claveInvitado(pedidoId)))
                || sesion.getAttribute(claveInvitado(pedidoId)) instanceof String)) {
            return null;
        }
        if (autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(autoridad -> "ROLE_CLIENTE".equals(autoridad.getAuthority()))) {
            return UUID.fromString(autenticacion.getName());
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Abre el pago desde el navegador donde registraste el pedido");
    }

}
