package com.negocio.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.negocio.dto.VentaRequest;
import com.negocio.entidades.Venta;
import com.negocio.entidades.VentaDetalle;
import com.negocio.service.VentaService;

@RestController
@RequestMapping("/api/ventas")
public class VentaController {

    private final VentaService ventaService;

    // CONSTRUCTOR
    public VentaController(VentaService ventaService) {
        this.ventaService = ventaService;
    }

    // LISTAR VENTAS
    @GetMapping
    public List<Venta> listarVentas() {
        return ventaService.listarVentas();
    }

    // BUSCAR VENTA POR ID
    @GetMapping("/{id}")
    public Venta buscarVenta(
            @PathVariable("id") UUID id) {

        return ventaService.buscarVenta(id);
    }

    // LISTAR DETALLES DE UNA VENTA
    @GetMapping("/{id}/detalles")
    public List<VentaDetalle> listarDetalles(
            @PathVariable("id") UUID id) {

        return ventaService.listarDetalles(id);
    }

    // REGISTRAR VENTA
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Venta registrarVenta(
            @RequestBody VentaRequest datos) {

        return ventaService.registrarVenta(datos);
    }

    // EDITAR VENTA
    @PutMapping("/{id}")
    public Venta actualizarVenta(
            @PathVariable("id") UUID id,
            @RequestBody VentaRequest datos) {

        return ventaService.actualizarVenta(id, datos);
    }

    // ELIMINAR VENTA
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarVenta(
            @PathVariable("id") UUID id) {

        ventaService.eliminarVenta(id);
    }
}