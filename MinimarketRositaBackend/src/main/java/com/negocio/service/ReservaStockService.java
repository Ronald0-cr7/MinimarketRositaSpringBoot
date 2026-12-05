package com.negocio.service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.negocio.dto.ReservaStockRequest;
import com.negocio.entidades.Producto;
import com.negocio.entidades.ReservaStock;
import com.negocio.repository.ProductoRepository;
import com.negocio.repository.ReservaStockRepository;

@Service
public class ReservaStockService {

    private final ReservaStockRepository reservaRepository;
    private final ProductoRepository productoRepository;

    @Value("${rosita.carrito.reserva-minutos:7}")
    private long minutosReserva;

    public ReservaStockService(
            ReservaStockRepository reservaRepository,
            ProductoRepository productoRepository) {

        this.reservaRepository = reservaRepository;
        this.productoRepository = productoRepository;
    }

    // CONSULTAR CARRITO VIGENTE

    @Transactional(readOnly = true)
    public List<ReservaStock> listarReservas(UUID carritoId) {

        return reservaRepository
                .findByCarritoIdAndExpiraEnAfter(
                        carritoId, OffsetDateTime.now());
    }

    // RESERVAR O ACTUALIZAR PRODUCTO

    @Transactional
    public ReservaStock reservarProducto(
            UUID carritoId,
            ReservaStockRequest datos,
            OffsetDateTime vencimientoSesion) {

        // VALIDAR DATOS

        if (carritoId == null ||
            datos == null ||
            datos.getProductoId() == null ||
            datos.getProductoId() <= 0 ||
            datos.getCantidad() == null ||
            datos.getCantidad() <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Producto o cantidad inválida");
        }

        // BLOQUEAR PRODUCTO

        Producto producto = productoRepository
                .buscarParaVenta(datos.getProductoId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Producto no encontrado"));

        // VALIDAR DISPONIBILIDAD DEL PRODUCTO

        if (!Boolean.TRUE.equals(producto.getActivo()) ||
            Boolean.TRUE.equals(producto.getEliminado()) ||
            !Boolean.TRUE.equals(
                    producto.getCategoria().getActivo())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Producto no disponible");
        }

        OffsetDateTime ahora = OffsetDateTime.now();

        List<ReservaStock> reservas =
                reservaRepository.findByCarritoId(carritoId);

        // ESTABLECER VENCIMIENTO DEL CARRITO

        OffsetDateTime vencimiento = reservas.stream()
                .map(ReservaStock::getExpiraEn)
                .min(OffsetDateTime::compareTo)
                .orElse(ahora.plusMinutes(minutosReserva));

        // CONSERVAR VENCIMIENTO ORIGINAL DE LA SESIÓN

        if (vencimientoSesion != null &&
            vencimientoSesion.isBefore(vencimiento)) {

            vencimiento = vencimientoSesion;
        }

        // VALIDAR QUE EL CARRITO NO HAYA VENCIDO

        if (!vencimiento.isAfter(ahora)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El carrito ha vencido. Inicia una nueva compra");
        }

        // CONSULTAR STOCK RESERVADO POR OTROS CLIENTES

        Long reservadoPorOtros = reservaRepository
                .obtenerReservadoPorOtrosCarritos(
                        producto.getId(), carritoId);

        long stockDisponible = producto.getStock()
                - (reservadoPorOtros == null
                        ? 0L : reservadoPorOtros);

        // VALIDAR STOCK SUFICIENTE

        if (datos.getCantidad() > stockDisponible) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stock insuficiente. Disponible: "
                    + Math.max(0, stockDisponible));
        }

        // BUSCAR O CREAR RESERVA

        ReservaStock reserva = reservaRepository
                .findByCarritoIdAndProducto_Id(
                        carritoId, producto.getId())
                .orElseGet(ReservaStock::new);

        reserva.setCarritoId(carritoId);
        reserva.setProducto(producto);
        reserva.setCantidad(datos.getCantidad());
        reserva.setExpiraEn(vencimiento);

        // GUARDAR RESERVA

        return reservaRepository.saveAndFlush(reserva);
    }

    // QUITAR PRODUCTO DEL CARRITO

    @Transactional
    public void quitarProducto(
            UUID carritoId,
            Long productoId) {

        reservaRepository
                .deleteByCarritoIdAndProducto_Id(
                        carritoId, productoId);
    }

    // VACIAR CARRITO

    @Transactional
    public void vaciarCarrito(UUID carritoId) {

        reservaRepository.deleteByCarritoId(carritoId);
    }

    // LIMPIAR RESERVAS VENCIDAS

    @Transactional
    public void limpiarReservasVencidas() {

        reservaRepository.deleteByExpiraEnLessThanEqual(
                OffsetDateTime.now());
    }
}