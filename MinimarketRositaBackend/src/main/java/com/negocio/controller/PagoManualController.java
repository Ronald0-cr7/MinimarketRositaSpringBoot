package com.negocio.controller;

import com.negocio.security.AdminUserDetailsService.AdministradorAutenticado;
import com.negocio.service.PagoManualService;
import com.negocio.service.PedidoService;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class PagoManualController {
    private final PagoManualService pagos;
    private final PedidoService pedidos;

    public PagoManualController(PagoManualService pagos, PedidoService pedidos) {
        this.pagos = pagos;
        this.pedidos = pedidos;
    }

    @GetMapping("/pagos-manuales/metodos")
    public List<String> metodos() {
        return pagos.metodosActivos();
    }

    @GetMapping("/pagos-manuales/{pedido}")
    public ResponseEntity<Map<String, Object>> estado(@PathVariable UUID pedido, Authentication auth,
                                                       HttpServletRequest solicitud) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(pagos.estado(pedido, PagoController.clienteParaPago(pedido, auth, solicitud)));
    }

    @PostMapping(value = "/pagos-manuales/{pedido}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public void registrar(@PathVariable UUID pedido, @RequestParam UUID destinoId, @RequestParam String operacion,
                          @RequestParam BigDecimal monto, @RequestParam MultipartFile comprobante,
                          Authentication auth, HttpServletRequest solicitud) {
        pagos.registrar(pedido, PagoController.clienteParaPago(pedido, auth, solicitud),
                destinoId, operacion, monto, comprobante);
    }

    @GetMapping("/pagos-manuales/{pedido}/qr/{destino}")
    public ResponseEntity<byte[]> qr(@PathVariable UUID pedido, @PathVariable UUID destino,
                                    Authentication auth, HttpServletRequest solicitud) {
        return imagen(pagos.qr(pedido, PagoController.clienteParaPago(pedido, auth, solicitud), destino));
    }

    @GetMapping("/admin/pagos-manuales/destinos")
    public ResponseEntity<List<Map<String, Object>>> destinos() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(pagos.destinosAdmin());
    }

    @PostMapping(value = "/admin/pagos-manuales/destinos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public void configurar(@RequestParam String metodo, @RequestParam String titular,
                           @RequestParam(required = false) String banco, @RequestParam(required = false) String cuenta,
                           @RequestParam(required = false) String cci, @RequestParam(required = false) MultipartFile qr) {
        pagos.configurar(metodo, titular, banco, cuenta, cci, qr);
    }

    @PatchMapping("/admin/pagos-manuales/destinos/{destino}/desactivar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactivar(@PathVariable UUID destino) {
        pagos.desactivar(destino);
    }

    @GetMapping("/admin/pagos-manuales/destinos/{destino}/qr")
    public ResponseEntity<byte[]> qrAdmin(@PathVariable UUID destino) {
        return imagen(pagos.qrAdmin(destino));
    }

    @GetMapping("/admin/pagos-manuales")
    public ResponseEntity<List<Map<String, Object>>> revisarListado(
            @RequestParam(defaultValue = "true") boolean pendientes, @RequestParam(defaultValue = "0") int pagina) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(pagos.revisionAdmin(pendientes, pagina));
    }

    @GetMapping("/admin/pagos-manuales/{pago}/comprobante")
    public ResponseEntity<byte[]> comprobante(@PathVariable UUID pago) {
        return imagen(pagos.comprobante(pago));
    }

    @PatchMapping("/admin/pagos-manuales/{pago}/revision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revisar(@PathVariable UUID pago, @AuthenticationPrincipal AdministradorAutenticado admin,
                        @RequestBody Revision datos) {
        if (datos.aprobar() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica si apruebas o rechazas el pago");
        }
        pagos.revisar(pago, admin.id(), datos.aprobar(), datos.monto(), datos.motivo());
    }

    public record Revision(Boolean aprobar, BigDecimal monto, String motivo) {}

    @PatchMapping("/admin/pagos-manuales/{pago}/devolucion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void devolver(@PathVariable UUID pago, @AuthenticationPrincipal AdministradorAutenticado admin,
                         @RequestBody Devolucion datos) {
        pedidos.cancelarConDevolucionManual(pago, admin.id(), datos.monto(), datos.operacion());
    }

    public record Devolucion(BigDecimal monto, String operacion) {}

    private static ResponseEntity<byte[]> imagen(byte[] bytes) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff").body(bytes);
    }
}
