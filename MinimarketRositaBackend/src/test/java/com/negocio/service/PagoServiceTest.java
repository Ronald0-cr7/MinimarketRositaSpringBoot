package com.negocio.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PagoServiceTest {
    private final JdbcTemplate bd = mock(JdbcTemplate.class);
    private final MercadoPagoService mp = mock(MercadoPagoService.class);
    private final PagoService pagos = new PagoService(bd, mock(TransactionTemplate.class), mp);
    private final UUID pedidoId = UUID.randomUUID();
    private final UUID pagoId = UUID.randomUUID();
    private final UUID clave = UUID.randomUUID();
    private final String ordenId = "ORDTST123";
    private final String buscar = "SELECT * FROM public.pagos WHERE pedido_id=? FOR UPDATE";

    @BeforeEach
    void configurar() {
        when(mp.ambiente()).thenReturn("Prueba");
        when(bd.queryForList(buscar, pedidoId)).thenReturn(List.of(Map.of(
                "id", pagoId, "estado", "Pendiente", "mp_order_id", ordenId, "ambiente", "Prueba",
                "monto", new BigDecimal("25.50"), "idempotency_key", clave)));
    }

    @Test
    void produccionRequiereRetornoHttpsYFirmaAntesDeIniciarCheckout() {
        when(mp.ambiente()).thenReturn("Produccion");
        ReflectionTestUtils.setField(pagos, "urlRetorno", "");
        ReflectionTestUtils.setField(pagos, "secretoWebhook", "");
        assertThrows(ResponseStatusException.class, pagos::verificarConfiguracionCheckout);

        ReflectionTestUtils.setField(pagos, "secretoWebhook", "secret-de-prueba");
        assertThrows(ResponseStatusException.class, pagos::verificarConfiguracionCheckout);
        ReflectionTestUtils.setField(pagos, "urlRetorno", "http://tienda.example/resultado-pago.html");
        assertThrows(ResponseStatusException.class, pagos::verificarConfiguracionCheckout);
        ReflectionTestUtils.setField(pagos, "urlRetorno", "https://tienda.example/vistas/tienda/resultado-pago.html");
        assertDoesNotThrow(pagos::verificarConfiguracionCheckout);
        verifyNoInteractions(bd);
    }

    @Test
    void ordenDePruebaNoPuedeConciliarseEnProduccion() {
        when(mp.ambiente()).thenReturn("Produccion");
        when(bd.queryForList(buscar, pedidoId)).thenReturn(List.of(Map.of(
                "id", pagoId, "estado", "Pendiente", "mp_order_id", ordenId, "ambiente", "Produccion",
                "monto", new BigDecimal("25.50"), "idempotency_key", clave)));
        when(mp.consultar(ordenId)).thenReturn(orden("processed", "accredited"));
        assertThrows(ResponseStatusException.class, () -> pagos.cerrarParaCancelarPedido(pedidoId));
        verify(mp, never()).reembolsar(anyString(), anyString());
        verify(bd, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void persisteLaCancelacionSoloCuandoElProveedorLaConfirma() {
        when(mp.consultar(ordenId)).thenReturn(orden("created", "created"), orden("canceled", "canceled"));
        pagos.cerrarParaCancelarPedido(pedidoId);
        verify(mp).cancelar(ordenId, clave + "-cancel");
        verify(bd).update(contains("UPDATE public.pagos"), eq("Cancelado"), eq("canceled"), eq("canceled"),
                eq("Cancelado"), eq(pagoId));
    }

    @Test
    void siElReembolsoSiguePendienteSeBloqueaLaCancelacionLocal() {
        when(mp.consultar(ordenId)).thenReturn(orden("processed", "accredited"));
        assertThrows(ResponseStatusException.class, () -> pagos.cerrarParaCancelarPedido(pedidoId));
        verify(mp).reembolsar(ordenId, clave + "-refund");
        verify(bd, never()).update(anyString(), any(Object[].class));
    }

    private Map<String, Object> orden(String estado, String detalle) {
        return Map.of("id", ordenId, "external_reference", pagoId.toString(), "currency", "PEN",
                "total_amount", "25.50", "status", estado, "status_detail", detalle);
    }
}
