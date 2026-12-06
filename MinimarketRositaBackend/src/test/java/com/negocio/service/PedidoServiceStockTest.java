package com.negocio.service;

import com.negocio.entidades.MovimientoInventario;
import com.negocio.entidades.Pedido;
import com.negocio.entidades.PedidoDetalle;
import com.negocio.entidades.Producto;
import com.negocio.repository.*;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PedidoServiceStockTest {
    private final PedidoRepository pedidos = mock(PedidoRepository.class);
    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final PedidoDetalleRepository detalles = mock(PedidoDetalleRepository.class);
    private final MovimientoInventarioRepository movimientos = mock(MovimientoInventarioRepository.class);
    private final PedidoService servicio = new PedidoService(pedidos, detalles, productos, movimientos,
            mock(VentaRepository.class), mock(EntityManager.class), mock(ReservaStockRepository.class),
            mock(PagoService.class), mock(PagoManualService.class));
    private final Pedido pedido = new Pedido();
    private final Producto producto = new Producto();

    @BeforeEach
    void configurarPedidoConStockYaDescontado() {
        pedido.setId(UUID.randomUUID());
        pedido.setEstado("Pendiente");
        pedido.setMetodoPago("EFECTIVO");
        producto.setId(1L);
        producto.setStock(8);
        var detalle = new PedidoDetalle();
        detalle.setProducto(producto);
        detalle.setCantidad(2);
        var salida = new MovimientoInventario();
        salida.setProducto(producto);
        salida.setDelta(-2);

        when(pedidos.buscarParaModificar(pedido.getId())).thenReturn(Optional.of(pedido));
        when(pedidos.saveAndFlush(pedido)).thenReturn(pedido);
        when(productos.buscarParaVenta(producto.getId())).thenReturn(Optional.of(producto));
        when(detalles.findByPedido_Id(pedido.getId())).thenReturn(List.of(detalle));
        when(movimientos.findByMotivoAndTipo("Pedido pendiente: " + pedido.getId(), "Salida")).thenReturn(List.of(salida));
    }

    @Test
    void confirmarYAtenderNoDescuentanStockOtraVez() {
        assertEquals("Confirmado", servicio.confirmarPedido(pedido.getId()).getEstado());
        assertEquals("Atendido", servicio.atenderPedido(pedido.getId()).getEstado());
        assertEquals(8, producto.getStock());
        verify(productos, never()).save(any());
        verify(movimientos, never()).save(any());
    }

    @Test
    void cancelarDevuelveLasUnidadesUnaSolaVez() {
        assertEquals("Cancelado", servicio.cancelarPedido(pedido.getId()).getEstado());
        assertThrows(ResponseStatusException.class, () -> servicio.cancelarPedido(pedido.getId()));
        assertEquals(10, producto.getStock());
        verify(productos).save(producto);
        verify(movimientos).save(argThat(entrada -> entrada.getDelta() == 2 && "Entrada".equals(entrada.getTipo())));
    }
}
