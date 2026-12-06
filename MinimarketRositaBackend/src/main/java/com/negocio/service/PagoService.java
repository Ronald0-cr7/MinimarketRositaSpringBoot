package com.negocio.service;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PagoService {
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final MercadoPagoService mp;
    public PagoService(JdbcTemplate db, TransactionTemplate tx, MercadoPagoService mp) { this.db=db; this.tx=tx; this.mp=mp; }
    private ResponseStatusException error(String mensaje) { return new ResponseStatusException(HttpStatus.CONFLICT,mensaje); }
    private Map<String,Object> uno(String sql,Object... args) {
        var filas=db.queryForList(sql,args);
        if(filas.size()!=1) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Registro no encontrado o ambiguo");
        return filas.get(0);
    }
    public Map<String, Object> resumenPedido(UUID id, UUID cliente) {
        return uno("""
                SELECT id, numero, estado, total_estimado
                FROM public.pedidos
                WHERE id=? AND cuenta_cliente_id IS NOT DISTINCT FROM ? AND metodo_pago='MERCADO_PAGO'
                """, id, cliente);
    }
    public Map<String, Object> estado(UUID id, UUID cliente) {
        return uno("""
                SELECT g.id, g.pedido_id, g.estado, g.monto, g.moneda
                FROM public.pagos g JOIN public.pedidos p ON p.id=g.pedido_id
                WHERE p.id=? AND p.cuenta_cliente_id IS NOT DISTINCT FROM ? AND p.metodo_pago='MERCADO_PAGO'
                """, id, cliente);
    }

    public void actualizar(String ordenId) {
        tx.executeWithoutResult(status -> {
            var pago = uno("SELECT * FROM public.pagos WHERE mp_order_id=? FOR UPDATE", ordenId);
            sincronizar(pago, ordenId);
        });
    }

    @Transactional
    public void cerrarParaCancelarPedido(UUID pedidoId) {
        var filas = db.queryForList("SELECT * FROM public.pagos WHERE pedido_id=? FOR UPDATE", pedidoId);
        if (filas.isEmpty()) return;
        if (filas.size() != 1) throw error("Pedido con más de un registro de pago");
        var pago = filas.get(0);
        if (Set.of("Cancelado", "Vencido", "Reembolsado").contains(pago.get("estado"))) return;

        String ordenId = Objects.toString(pago.get("mp_order_id"), "");
        if (ordenId.isBlank()) throw error("El pago todavía no tiene una orden verificable en Mercado Pago");

        var orden = consultarOrden(pago, ordenId);
        if (!esCierreConfirmado(orden)) {
            String estado = Objects.toString(orden.get("status"), "");
            String clave = pago.get("idempotency_key").toString();
            switch (estado) {
                case "created", "action_required" -> mp.cancelar(ordenId, clave + "-cancel");
                case "processed" -> mp.reembolsar(ordenId, clave + "-refund");
                default -> throw error("Mercado Pago todavía no permite cancelar o reembolsar este pago");
            }
            orden = consultarOrden(pago, ordenId);
        }
        if (!esCierreConfirmado(orden)) throw error("Mercado Pago todavía no confirma la cancelación o el reembolso");
        guardarEstado(pago, orden);
    }

    private boolean esCierreConfirmado(Map<String, Object> orden) {
        String estado = Objects.toString(orden.get("status"), "");
        return Set.of("canceled", "refunded").contains(estado) ||
                ("processed".equals(estado) && "refunded".equals(orden.get("status_detail")));
    }

    private void sincronizar(Map<String, Object> pago, String ordenId) {
        guardarEstado(pago, consultarOrden(pago, ordenId));
    }

    private Map<String, Object> consultarOrden(Map<String, Object> pago, String ordenId) {
        if (!mp.ambiente().equals(pago.get("ambiente"))) throw error("Ambiente de pago diferente");
        var orden = mp.consultar(ordenId);
        verificarAmbienteOrden(pago.get("ambiente").toString(), ordenId, orden);
        if (!ordenId.equals(orden.get("id"))
                || !pago.get("id").toString().equals(orden.get("external_reference"))
                || !"PEN".equals(orden.get("currency"))
                || !mismoImporte(pago.get("monto"), orden.get("total_amount"))) {
            throw error("La orden de Mercado Pago no coincide con el pago");
        }
        return orden;
    }

    private void verificarAmbienteOrden(String ambiente, String id, Map<String, Object> orden) {
        if ("Produccion".equals(ambiente)
                && (id.toUpperCase(Locale.ROOT).startsWith("ORDTST") || Boolean.FALSE.equals(orden.get("live_mode")))) {
            throw error("Mercado Pago devolvió una orden de prueba para un pago de producción");
        }
    }

    private boolean mismoImporte(Object esperado, Object recibido) {
        if (recibido == null) return false;
        try {
            return new BigDecimal(esperado.toString()).compareTo(new BigDecimal(recibido.toString())) == 0;
        } catch (NumberFormatException error) {
            return false;
        }
    }

    private void guardarEstado(Map<String, Object> pago, Map<String, Object> orden) {
        String status = Objects.toString(orden.get("status"), "");
        String detalle = Objects.toString(orden.get("status_detail"), "");
        String estado = switch (status) {
            case "processed" -> switch (detalle) {
                case "refunded" -> "Reembolsado";
                case "accredited" -> mismoImporte(pago.get("monto"), orden.get("total_paid_amount")) ? "Aprobado" : "Pendiente";
                default -> "Pendiente";
            };
            case "failed" -> "Rechazado";
            case "canceled" -> "expired".equals(detalle) ? "Vencido" : "Cancelado";
            case "refunded" -> "Reembolsado";
            case "created", "processing", "action_required" -> "Pendiente";
            default -> throw error("Estado de pago desconocido");
        };
        if (Set.of("Reembolsado", "Cancelado", "Vencido").contains(pago.get("estado"))) return;
        db.update("""
                UPDATE public.pagos SET estado=?,mp_status=?,mp_status_detail=?,actualizado_en=now(),
                    fecha_pago=CASE WHEN ?='Aprobado' THEN COALESCE(fecha_pago,now()) ELSE fecha_pago END
                WHERE id=?
                """, estado, status, detalle, estado, pago.get("id"));
    }
}
