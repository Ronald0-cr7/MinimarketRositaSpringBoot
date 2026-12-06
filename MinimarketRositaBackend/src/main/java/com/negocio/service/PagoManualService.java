package com.negocio.service;

import java.math.BigDecimal;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PagoManualService {
    private static final String CAMPOS_DESTINO = "d.id, d.metodo, d.titular, d.banco, d.cuenta, d.cci";
    private final JdbcTemplate db;

    public PagoManualService(JdbcTemplate db) {
        this.db = db;
    }

    public static boolean esManual(String metodo) {
        return "YAPE_QR".equals(metodo) || "TRANSFERENCIA".equals(metodo);
    }

    public List<String> metodosActivos() {
        return db.queryForList("SELECT DISTINCT metodo FROM public.destinos_pago_manual WHERE activo ORDER BY metodo", String.class);
    }

    // Se llama dentro de la transacción que guarda el pedido y consume la reserva.
    public void guardarDestinos(UUID pedido, String metodo) {
        int destinos = db.update("""
                INSERT INTO public.pedido_destinos_pago_manual (pedido_id, destino_id)
                SELECT ?, id FROM public.destinos_pago_manual WHERE metodo=? AND activo FOR SHARE
                """, pedido, metodo);
        if (destinos == 0) throw conflicto("Este medio de pago aún no está disponible");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> estado(UUID pedidoId, UUID cliente) {
        var pedido = pedidoCliente(pedidoId, cliente, false);
        var historial = db.queryForList("""
                SELECT id, destino_id, estado, operacion, motivo, registrado_en
                FROM public.pagos_manuales WHERE pedido_id=?
                ORDER BY (estado IN ('Pendiente','Aprobado','Reembolsado')) DESC, registrado_en DESC, id DESC LIMIT 1
                """, pedidoId);
        var pago = historial.isEmpty() ? Map.<String, Object>of() : historial.getFirst();
        boolean puedeEnviar = "Pendiente".equals(pedido.get("estado"))
                && (pago.isEmpty() || "Rechazado".equals(pago.get("estado")));
        var destinos = puedeEnviar ? db.queryForList("SELECT " + CAMPOS_DESTINO + """
                 FROM public.pedido_destinos_pago_manual pd JOIN public.destinos_pago_manual d ON d.id=pd.destino_id
                 WHERE pd.pedido_id=? ORDER BY d.banco, d.titular, d.id
                """, pedidoId) : List.of();
        return Map.of("pedido", pedido, "pago", pago, "destinos", destinos, "puedeEnviar", puedeEnviar);
    }

    @Transactional
    public void registrar(UUID pedidoId, UUID cliente, UUID destinoId, String operacion,
                          BigDecimal monto, MultipartFile archivo) {
        var pedido = pedidoCliente(pedidoId, cliente, true);
        if (!"Pendiente".equals(pedido.get("estado"))) throw conflicto("El pedido no admite comprobantes");
        String metodo = pedido.get("metodo_pago").toString();
        if (!existe("""
                SELECT EXISTS (SELECT 1 FROM public.pedido_destinos_pago_manual pd
                    JOIN public.destinos_pago_manual d ON d.id=pd.destino_id
                    WHERE pd.pedido_id=? AND d.id=? AND d.metodo=?)
                """, pedidoId, destinoId, metodo)) {
            throw invalido("Elige un destino de pago del pedido");
        }
        validarMonto(monto, pedido);
        String numero = normalizarOperacion(operacion);
        if (existe("""
                SELECT EXISTS (SELECT 1 FROM public.pagos_manuales WHERE pedido_id=?
                    AND estado IN ('Pendiente','Aprobado'))
                """, pedidoId)) throw conflicto("El pedido ya tiene un pago enviado o aprobado");

        byte[] imagen = ImagenPago.validar(archivo);
        try {
            db.update("""
                    INSERT INTO public.pagos_manuales (pedido_id,destino_id,metodo,operacion,monto,comprobante,huella)
                    VALUES (?,?,?,?,?,?,?)
                    """, pedidoId, destinoId, metodo, numero, monto, imagen, huella(imagen));
        } catch (DuplicateKeyException e) {
            throw conflicto("La operación o el comprobante ya están registrados");
        }
    }

    private static byte[] huella(byte[] imagen) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(imagen);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public List<Map<String, Object>> destinosAdmin() {
        return db.queryForList("SELECT " + CAMPOS_DESTINO + """
                , d.activo FROM public.destinos_pago_manual d WHERE d.activo
                ORDER BY d.metodo, d.banco, d.titular
                """);
    }

    @Transactional
    public void configurar(String metodo, String titular, String banco, String cuenta, String cci, MultipartFile qr) {
        if (!esManual(metodo)) throw invalido("Método de pago inválido");
        String nombre = texto(titular, 120, "Indica el titular");
        try {
            if ("YAPE_QR".equals(metodo)) {
                byte[] imagen = ImagenPago.validar(qr);
                db.update("UPDATE public.destinos_pago_manual SET activo=false WHERE metodo='YAPE_QR' AND activo");
                db.update("INSERT INTO public.destinos_pago_manual (metodo,titular,qr) VALUES (?,?,?)",
                        metodo, nombre, imagen);
            } else {
                String entidad = texto(banco, 80, "Indica el banco");
                String numero = digitos(cuenta);
                String interbancaria = digitos(cci);
                if (!numero.matches("[0-9]{6,24}") || !interbancaria.matches("([0-9]{20})?")) {
                    throw invalido("Revisa el número de cuenta y el CCI de 20 dígitos");
                }
                db.update("""
                        INSERT INTO public.destinos_pago_manual (metodo,titular,banco,cuenta,cci) VALUES (?,?,?,?,?)
                        """, metodo, nombre, entidad, numero, interbancaria.isEmpty() ? null : interbancaria);
            }
        } catch (DuplicateKeyException e) {
            throw conflicto("Ya existe una configuración activa para este destino");
        }
    }

    public void desactivar(UUID destino) {
        if (db.update("UPDATE public.destinos_pago_manual SET activo=false WHERE id=? AND activo", destino) == 0) {
            throw noEncontrado();
        }
    }

    public byte[] qr(UUID pedido, UUID cliente, UUID destino) {
        pedidoCliente(pedido, cliente, false);
        return imagen("""
                SELECT d.qr FROM public.destinos_pago_manual d
                JOIN public.pedido_destinos_pago_manual pd ON pd.destino_id=d.id
                WHERE pd.pedido_id=? AND d.id=? AND d.qr IS NOT NULL
                """, pedido, destino);
    }

    public byte[] qrAdmin(UUID destino) {
        return imagen("SELECT qr FROM public.destinos_pago_manual WHERE id=? AND qr IS NOT NULL", destino);
    }

    public byte[] comprobante(UUID pago) {
        return imagen("SELECT comprobante FROM public.pagos_manuales WHERE id=?", pago);
    }

    public List<Map<String, Object>> revisionAdmin(boolean pendientes, int pagina) {
        if (pagina < 0 || pagina > 100_000) throw invalido("Página inválida");
        return db.queryForList("""
                SELECT m.id, m.pedido_id, p.numero, p.estado AS estado_pedido, m.metodo, m.operacion, m.monto, m.estado,
                       m.registrado_en, m.revisado_en, m.motivo, m.operacion_devolucion, d.titular, d.banco, d.cuenta, d.cci
                FROM public.pagos_manuales m JOIN public.pedidos p ON p.id=m.pedido_id
                JOIN public.destinos_pago_manual d ON d.id=m.destino_id
                WHERE (m.estado='Pendiente')=?
                ORDER BY m.registrado_en DESC, m.id DESC LIMIT 21 OFFSET ?
                """, pendientes, pagina * 20);
    }

    @Transactional
    public void revisar(UUID pagoId, Long admin, boolean aprobar, BigDecimal monto, String motivo) {
        // Las transiciones de pedidos y pagos se serializan con el mismo bloqueo.
        var pedido = uno("""
                SELECT p.estado, p.total_estimado, p.metodo_pago FROM public.pedidos p
                JOIN public.pagos_manuales m ON m.pedido_id=p.id WHERE m.id=? FOR UPDATE OF p
                """, pagoId);
        if (!"Pendiente".equals(pedido.get("estado"))) throw conflicto("El pedido ya cambió de estado");
        var pago = uno("SELECT estado,monto,metodo FROM public.pagos_manuales WHERE id=?", pagoId);
        if (!"Pendiente".equals(pago.get("estado"))) throw conflicto("Este comprobante ya fue revisado");
        String razon = aprobar ? null : texto(motivo, 300, "Indica el motivo del rechazo");
        if (aprobar) {
            validarMonto(monto, pedido);
            if (monto.compareTo((BigDecimal) pago.get("monto")) != 0
                    || !pedido.get("metodo_pago").equals(pago.get("metodo"))) {
                throw conflicto("El comprobante no coincide con el pedido");
            }
        }
        db.update("""
                UPDATE public.pagos_manuales SET estado=?,revisado_en=now(),revisado_por=?,motivo=? WHERE id=?
                """, aprobar ? "Aprobado" : "Rechazado", admin, razon, pagoId);
    }

    public void exigirAprobado(UUID pedido, String metodo, BigDecimal monto) {
        if (!existe("""
                SELECT EXISTS (SELECT 1 FROM public.pagos_manuales
                    WHERE pedido_id=? AND metodo=? AND monto=? AND estado='Aprobado')
                """, pedido, metodo, monto)) throw conflicto("Se requiere verificar y aprobar el pago manual");
    }

    public void verificarCancelacion(UUID pedido) {
        if (existe("""
                SELECT EXISTS (SELECT 1 FROM public.pagos_manuales WHERE pedido_id=?
                    AND estado IN ('Pendiente','Aprobado'))
                """, pedido)) throw conflicto("Revisa el comprobante o registra la devolución desde Pagos manuales");
    }

    // Participa en la misma transacción que cancela el pedido y repone el inventario.
    public UUID registrarDevolucion(UUID pago, Long admin, BigDecimal monto, String operacion) {
        var pedido = uno("""
                SELECT p.id,p.estado,p.total_estimado FROM public.pedidos p
                JOIN public.pagos_manuales m ON m.pedido_id=p.id WHERE m.id=? FOR UPDATE OF p
                """, pago);
        if (!List.of("Pendiente", "Confirmado").contains(pedido.get("estado"))) {
            throw conflicto("El pedido ya no admite cancelación");
        }
        validarMonto(monto, pedido);
        try {
            if (db.update("""
                    UPDATE public.pagos_manuales SET estado='Reembolsado',devuelto_en=now(),
                        devuelto_por=?,operacion_devolucion=?
                    WHERE id=? AND estado='Aprobado' AND monto=?
                    """, admin, normalizarOperacion(operacion), pago, monto) != 1) {
                throw conflicto("Se requiere un pago aprobado por el monto devuelto");
            }
        } catch (DuplicateKeyException e) {
            throw conflicto("Esa operación de devolución ya fue registrada");
        }
        return (UUID) pedido.get("id");
    }

    private Map<String, Object> pedidoCliente(UUID pedido, UUID cliente, boolean bloqueo) {
        return uno("""
                SELECT id, numero, estado, metodo_pago, total_estimado FROM public.pedidos
                WHERE id=? AND cuenta_cliente_id IS NOT DISTINCT FROM ?
                    AND metodo_pago IN ('YAPE_QR','TRANSFERENCIA')
                    AND (cuenta_cliente_id IS NULL OR EXISTS (
                        SELECT 1 FROM public.clientes c WHERE c.id=cuenta_cliente_id AND c.activo))
                """ + (bloqueo ? " FOR UPDATE" : ""), pedido, cliente);
    }

    private void validarMonto(BigDecimal monto, Map<String, Object> pedido) {
        if (monto == null || monto.signum() <= 0 || monto.stripTrailingZeros().scale() > 2
                || monto.compareTo((BigDecimal) pedido.get("total_estimado")) != 0) {
            throw invalido("El monto debe coincidir con el total exacto del pedido");
        }
    }

    private Map<String, Object> uno(String sql, Object... valores) {
        var filas = db.queryForList(sql, valores);
        if (filas.isEmpty()) throw noEncontrado();
        return filas.getFirst();
    }

    private byte[] imagen(String sql, Object... valores) {
        var filas = db.query(sql, (rs, i) -> rs.getBytes(1), valores);
        if (filas.isEmpty()) throw noEncontrado();
        return filas.getFirst();
    }

    private boolean existe(String sql, Object... valores) {
        return Boolean.TRUE.equals(db.queryForObject(sql, Boolean.class, valores));
    }

    private static String texto(String valor, int max, String error) {
        String limpio = valor == null ? "" : valor.strip();
        if (limpio.isEmpty() || limpio.length() > max || limpio.chars().anyMatch(Character::isISOControl)) {
            throw invalido(error);
        }
        return limpio;
    }

    private static String digitos(String valor) {
        return valor == null ? "" : valor.strip().replace(" ", "").replace("-", "");
    }

    private static String normalizarOperacion(String operacion) {
        String numero = operacion == null || operacion.length() > 64 ? ""
                : operacion.strip().toUpperCase(Locale.ROOT).replace(" ", "").replace("-", "");
        if (!numero.matches("[A-Z0-9]{4,32}")) throw invalido("Ingresa un número de operación válido");
        return numero;
    }

    private static ResponseStatusException noEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro no encontrado");
    }

    private static ResponseStatusException conflicto(String mensaje) {
        return new ResponseStatusException(HttpStatus.CONFLICT, mensaje);
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
