package com.negocio.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.negocio.dto.PedidoRequest;
import com.negocio.entidades.Pedido;
import com.negocio.entidades.PedidoDetalle;
import com.negocio.service.PedidoService;

@RestController
@RequestMapping("/api/pedidos")
public class PedidoController {

    private final PedidoService pedidoService;

    public PedidoController(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail mostrarErrorPedido(ResponseStatusException error) {
        return error.getBody();
    }

    // LISTAR PEDIDOS
    @GetMapping
    public List<Pedido> listarPedidos() {
        return pedidoService.listarPedidos();
    }

    // BUSCAR PEDIDO
    @GetMapping("/{id}")
    public Pedido buscarPedido(@PathVariable("id") UUID id) {
        return pedidoService.buscarPedido(id);
    }

    // LISTAR DETALLES
    @GetMapping("/{id}/detalles")
    public List<PedidoDetalle> listarDetalles(
            @PathVariable("id") UUID id) {

        return pedidoService.listarDetalles(id);
    }

    // REGISTRAR PEDIDO
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Pedido registrarPedido(
            @RequestBody PedidoRequest datos) {

        return pedidoService.registrarPedido(datos);
    }

    // CONFIRMAR PEDIDO
    @PatchMapping("/{id}/confirmar")
    public Pedido confirmarPedido(
            @PathVariable("id") UUID id) {

        return pedidoService.confirmarPedido(id);
    }

    // CANCELAR PEDIDO Y DEVOLVER STOCK
    @PatchMapping("/{id}/cancelar")
    public Pedido cancelarPedido(
            @PathVariable("id") UUID id) {

        return pedidoService.cancelarPedido(id);
    }

    // ATENDER PEDIDO SIN GENERAR VENTA PRESENCIAL
    @PatchMapping("/{id}/atender")
    public Pedido atenderPedido(
            @PathVariable("id") UUID id) {

        return pedidoService.atenderPedido(id);
    }
}
