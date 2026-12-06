package com.negocio.controller;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.negocio.dto.ReservaStockRequest;
import com.negocio.dto.PedidoRequest;
import com.negocio.entidades.Pedido;
import com.negocio.service.PedidoService;
import com.negocio.service.PagoManualService;
import com.negocio.service.ClienteService;
import com.negocio.entidades.ReservaStock;
import com.negocio.service.ReservaStockService;

import jakarta.servlet.http.HttpSession;

@RestController
@RequestMapping("/api/carrito")
public class ReservaStockController {

    private final ReservaStockService reservaService;
    private final PedidoService pedidoService;
    private final ClienteService clienteService;

    public ReservaStockController(
            ReservaStockService reservaService, PedidoService pedidoService, ClienteService clienteService) {

        this.reservaService = reservaService;
        this.pedidoService = pedidoService;
        this.clienteService = clienteService;
    }

    // OBTENER IDENTIFICADOR DEL CARRITO

    private UUID obtenerCarritoId(HttpSession session) {

        UUID carritoId = (UUID)
                session.getAttribute("carritoId");

        if (carritoId == null) {

            carritoId = UUID.randomUUID();

            session.setAttribute("carritoId", carritoId);
        }

        return carritoId;
    }

    // CONSULTAR CARRITO

    @GetMapping
    public List<ReservaStock> consultarCarrito(
            HttpSession session) {

        synchronized (session) {

            return reservaService.listarReservas(
                    obtenerCarritoId(session));
        }
    }

    // AGREGAR O ACTUALIZAR PRODUCTO

    @PostMapping("/reservar")
    public ReservaStock reservarProducto(
            @RequestBody ReservaStockRequest datos,
            HttpSession session) {

        synchronized (session) {

            OffsetDateTime vencimiento = (OffsetDateTime)
                    session.getAttribute("carritoVencimiento");

            // VALIDAR VENCIMIENTO DEL CARRITO

            if (vencimiento != null &&
                !vencimiento.isAfter(OffsetDateTime.now())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "El carrito ha vencido. Inicia una nueva compra");
            }

            // RESERVAR PRODUCTO

            ReservaStock reserva = reservaService.reservarProducto(
                    obtenerCarritoId(session),
                    datos,
                    vencimiento);

            // CONSERVAR VENCIMIENTO ORIGINAL

            session.setAttribute(
                    "carritoVencimiento",
                    reserva.getExpiraEn());

            return reserva;
        }
    }

    // QUITAR PRODUCTO DEL CARRITO

    @DeleteMapping("/productos/{productoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarProducto(
            @PathVariable Long productoId,
            HttpSession session) {

        synchronized (session) {

            reservaService.quitarProducto(
                    obtenerCarritoId(session),
                    productoId);
        }
    }

    // VACIAR CARRITO

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void vaciarCarrito(HttpSession session) {

        synchronized (session) {

            reservaService.vaciarCarrito(
                    obtenerCarritoId(session));

            session.removeAttribute("carritoId");

            session.removeAttribute("carritoVencimiento");
        }
    }
    @PostMapping("/pedido")
    @ResponseStatus(HttpStatus.CREATED)
    public Pedido finalizarCompra(@RequestBody PedidoRequest datos, HttpSession session, Authentication autenticacion) {
        synchronized (session) {
            UUID carritoId = (UUID) session.getAttribute("carritoId");
            OffsetDateTime vencimiento = (OffsetDateTime) session.getAttribute("carritoVencimiento");
            if (carritoId == null || vencimiento == null || !vencimiento.isAfter(OffsetDateTime.now())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Carrito vacío o vencido");
            }
            UUID clienteId = null;
            if (autenticacion != null && autenticacion.getAuthorities().stream()
                    .anyMatch(autoridad -> "ROLE_CLIENTE".equals(autoridad.getAuthority()))) {
                clienteId = clienteService.activo(UUID.fromString(autenticacion.getName())).getId();
            }
            Pedido pedido = pedidoService.registrarDesdeCarrito(datos, carritoId, clienteId);
            if (clienteId == null && PagoManualService.esManual(pedido.getMetodoPago())) {
                session.setAttribute(PagoController.claveInvitado(pedido.getId()), Boolean.TRUE);
            }
            session.removeAttribute("carritoId");
            session.removeAttribute("carritoVencimiento");
            return pedido;
        }
    }
}
