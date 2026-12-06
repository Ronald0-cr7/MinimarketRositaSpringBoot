package com.negocio.controller;

import com.negocio.service.PagoService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class WebhookPagoController {

    private static final Logger log =
            LoggerFactory.getLogger(WebhookPagoController.class);

    private final PagoService pagos;

    @Value("${MP_WEBHOOK_SECRET:}")
    private String secreto;

    public WebhookPagoController(PagoService pagos) {
        this.pagos = pagos;
    }

    @PostMapping("/api/webhook/mercadopago")
    @ResponseStatus(HttpStatus.OK)
    public void recibir(
            @RequestParam(value = "data.id", required = false) String id,
            @RequestParam(value = "type", required = false) String tipo,
            @RequestHeader(value = "x-signature", required = false) String firma,
            @RequestHeader(value = "x-request-id", required = false) String requestId,
            @RequestBody(required = false) Map<String, Object> body
    ) throws Exception {

        log.info("WEBHOOK MP: notificacion recibida");

        if (secreto == null || secreto.isBlank()) {
            log.error("WEBHOOK MP: secreto no configurado");
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE);
        }

        if (id == null || id.isBlank()) {
            log.warn("WEBHOOK MP: falta data.id");
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST);
        }

        if (firma == null || firma.isBlank()) {
            log.warn("WEBHOOK MP: falta x-signature");
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED);
        }

        Map<String, String> partes = new HashMap<>();

        for (String parte : firma.split(",")) {
            String[] kv = parte.trim().split("=", 2);

            if (kv.length == 2) {
                partes.put(kv[0].trim(), kv[1].trim());
            }
        }

        String ts = partes.get("ts");
        String v1 = partes.get("v1");

        if (ts == null || v1 == null
                || !ts.matches("[0-9]{1,16}")
                || !v1.matches("[a-fA-F0-9]{64}")) {

            log.warn("WEBHOOK MP: formato de firma invalido");

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED);
        }

        String camposFirma = "";

        if (requestId != null && !requestId.isBlank()) {
            camposFirma = "request-id:" + requestId + ";";
        }

        camposFirma += "ts:" + ts + ";";
        String manifest = "id:" + id + ";" + camposFirma;

        Mac mac = Mac.getInstance("HmacSHA256");

        mac.init(new SecretKeySpec(
                secreto.trim().getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"));

        byte[] calculada = mac.doFinal(
                manifest.getBytes(StandardCharsets.UTF_8));

        byte[] recibida = HexFormat.of().parseHex(v1);

        boolean coincide = MessageDigest.isEqual(calculada, recibida);
        // El SDK de Orders usa el ID original. Conservar también la variante normalizada.
        String idNormalizado = id.toLowerCase(Locale.ROOT);
        if (!coincide && !id.equals(idNormalizado)) {
            String manifestNormalizado = "id:" + idNormalizado + ";" + camposFirma;
            coincide = MessageDigest.isEqual(
                    mac.doFinal(manifestNormalizado.getBytes(StandardCharsets.UTF_8)), recibida);
        }
        if (!coincide) {

            log.warn("WEBHOOK MP: firma incorrecta");

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED);
        }

        log.info("WEBHOOK MP: firma validada correctamente");

        String evento = tipo;

        if (evento == null && body != null) {
            evento = Objects.toString(body.get("type"), "");
        }

        if (!"order".equals(evento)) {
            log.info("WEBHOOK MP: evento ignorado");
            return;
        }

        try {

            pagos.actualizar(id);

            log.info("WEBHOOK MP: orden sincronizada {}", id);

        } catch (Exception e) {

            log.error(
                    "WEBHOOK MP: error sincronizando orden {}. Tipo: {}",
                    id, e.getClass().getSimpleName());

            throw e;
        }
    }
}
