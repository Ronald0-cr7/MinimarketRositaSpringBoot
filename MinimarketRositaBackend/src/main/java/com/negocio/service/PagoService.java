package com.negocio.service;

import java.math.BigDecimal;
import java.net.URI;
import java.util.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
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
    @Value("${MP_RETURN_URL:}")
    private String urlRetorno;
    @Value("${MP_WEBHOOK_SECRET:}")
    private String secretoWebhook;
    public PagoService(JdbcTemplate db, TransactionTemplate tx, MercadoPagoService mp) { this.db=db; this.tx=tx; this.mp=mp; }
    private ResponseStatusException error(String mensaje) { return new ResponseStatusException(HttpStatus.CONFLICT,mensaje); }
    private Map<String,Object> uno(String sql,Object... args) {
        var filas=db.queryForList(sql,args);
        if(filas.size()!=1) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Registro no encontrado o ambiguo");
        return filas.get(0);
    }
    private Map<String,Object> pedido(UUID id,UUID cliente) {
        return uno("SELECT * FROM public.pedidos WHERE id=? AND cuenta_cliente_id IS NOT DISTINCT FROM ? FOR UPDATE",id,cliente);
    }
    public Map<String, Object> resumenPedido(UUID id, UUID cliente) {
        return uno("""
                SELECT id, numero, estado, total_estimado
                FROM public.pedidos
                WHERE id=? AND cuenta_cliente_id IS NOT DISTINCT FROM ? AND metodo_pago='MERCADO_PAGO'
                """, id, cliente);
    }
    private Map<String,Object> salida(Map<String,Object> p) {
        Map<String,Object> r=new LinkedHashMap<>();
        for(String k:List.of("id","pedido_id","estado","monto","moneda","checkout_url")) r.put(k,p.get(k));
        return r;
    }
    public void verificarConfiguracionCheckout() {
        retornoCheckout(mp.ambiente());
    }

    private URI retornoCheckout(String ambiente) {
        if ("Produccion".equals(ambiente) && (secretoWebhook == null || secretoWebhook.isBlank())) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Falta configurar el webhook de Mercado Pago");
        }
        if (urlRetorno.isBlank() && !"Produccion".equals(ambiente)) return null;
        URI retorno;
        try {
            retorno = URI.create(urlRetorno.trim());
        } catch (IllegalArgumentException error) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Configura una URL HTTPS de retorno válida");
        }
        if (!"https".equals(retorno.getScheme()) || retorno.getHost() == null || retorno.getUserInfo() != null
                || retorno.getQuery() != null || retorno.getFragment() != null
                || !retorno.getPath().endsWith("/resultado-pago.html")) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Configura la URL HTTPS de resultado-pago.html");
        }
        return retorno;
    }

    public Map<String,Object> iniciar(UUID id,UUID cliente,String correoInvitado) {
        String ambiente=mp.ambiente();
        URI retorno = retornoCheckout(ambiente);
        // Persistir la clave antes de contactar al proveedor para permitir reintentos seguros.
        Map<String,Object> pago=tx.execute(s->{
            var p=pedido(id,cliente);
            if(!"Pendiente".equals(p.get("estado")) || !"MERCADO_PAGO".equals(p.get("metodo_pago"))) throw error("Pedido no habilitado para pago");
            var existentes=db.queryForList("SELECT * FROM public.pagos WHERE pedido_id=?",id);
            if(existentes.isEmpty()) {
                db.update("INSERT INTO public.pagos (id,pedido_id,monto,moneda,estado,idempotency_key,ambiente) VALUES (?,?,?,'PEN','Pendiente',?,?)",UUID.randomUUID(),id,p.get("total_estimado"),UUID.randomUUID(),ambiente);
            }
            var r=uno("SELECT * FROM public.pagos WHERE pedido_id=?",id);
            if(!ambiente.equals(r.get("ambiente"))) throw error("Ambiente de pago diferente");
            return r;
        });
        if(!"Pendiente".equals(pago.get("estado")) || pago.get("mp_order_id")!=null) return salida(pago);
        return tx.execute(s->{
            var p=pedido(id,cliente);
            if(!"Pendiente".equals(p.get("estado"))) throw error("Pedido no pendiente");
            var actual=uno("SELECT * FROM public.pagos WHERE id=? FOR UPDATE",pago.get("id"));
            if(actual.get("mp_order_id")!=null || !"Pendiente".equals(actual.get("estado"))) return salida(actual);
            var items=new ArrayList<Map<String,Object>>();
            for(var d:db.queryForList("SELECT nombre_producto,cantidad,precio_unitario FROM public.pedido_detalles WHERE pedido_id=?",id))
                items.add(Map.of("title",d.get("nombre_producto"),"quantity",d.get("cantidad"),"unit_price",d.get("precio_unitario").toString()));
            BigDecimal delivery=new BigDecimal(p.get("costo_delivery").toString());
            if(delivery.signum()>0) items.add(Map.of("title","Delivery","quantity",1,"unit_price",delivery.toPlainString()));
            String correo = cliente == null ? correoInvitado :
                    uno("SELECT correo FROM public.clientes WHERE id=? AND activo=true",cliente).get("correo").toString();
            var datos = new LinkedHashMap<String, Object>(Map.of("type", "online", "processing_mode", "manual",
                    "total_amount", actual.get("monto").toString(), "external_reference", actual.get("id").toString(),
                    "description", "Pedido Minimarket Rosita", "items", items, "payer", Map.of("email", correo)));
            if (retorno != null) {
                String destino = retorno + "?id=" + id;
                datos.put("config", Map.of("online", Map.of("success_url", destino, "failure_url", destino,
                        "pending_url", destino, "auto_return", "all")));
            }
            var orden = mp.crear(datos, actual.get("idempotency_key").toString());
            String oid=Objects.toString(orden.get("id"),"");
            verificarAmbienteOrden(ambiente, oid, orden);
            String url=Objects.toString(orden.get("checkout_url"),"");
            URI uri=URI.create(url);
            String host=Objects.toString(uri.getHost(),"").toLowerCase(Locale.ROOT);
            if(oid.isBlank() || !"https".equals(uri.getScheme()) || !(host.equals("mercadopago.com.pe")||host.endsWith(".mercadopago.com.pe")||host.equals("mercadopago.com")||host.endsWith(".mercadopago.com"))) throw error("Respuesta de checkout inválida");
            db.update("UPDATE public.pagos SET mp_order_id=?,checkout_url=?,actualizado_en=now() WHERE id=?",oid,url,actual.get("id"));
            return salida(uno("SELECT * FROM public.pagos WHERE id=?",actual.get("id")));
        });
    }
    public Map<String,Object> estado(UUID id,UUID cliente) {
        String sql = "SELECT g.* FROM public.pagos g JOIN public.pedidos p ON p.id=g.pedido_id WHERE p.id=? AND p.cuenta_cliente_id IS NOT DISTINCT FROM ?";
        var pago = uno(sql, id, cliente);
        String ordenId = Objects.toString(pago.get("mp_order_id"), "");
        // El controlador valida el acceso antes de consultar al proveedor.
        if (!ordenId.isBlank() && mp.ambiente().equals(pago.get("ambiente"))
                && !"Reembolsado".equals(pago.get("estado"))) {
            actualizar(ordenId);
            pago = uno(sql, id, cliente);
        }
        return salida(pago);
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
