package com.negocio.controller;
import com.negocio.service.PagoService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
public class WebhookPagoController {
    private final PagoService pagos;
    @Value("${MP_WEBHOOK_SECRET:}") private String secreto;
    public WebhookPagoController(PagoService pagos){this.pagos=pagos;}
    @PostMapping("/api/webhook/mercadopago")
    public void recibir(@RequestParam("data.id") String id,@RequestHeader("x-signature") String firma,@RequestHeader("x-request-id") String requestId,@RequestBody(required=false) Map<String,Object> body) throws Exception {
        if(secreto.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        Map<String,String> partes=new HashMap<>();
        for(String parte:firma.split(",")){String[] kv=parte.trim().split("=",2);if(kv.length==2) partes.put(kv[0],kv[1]);}
        String ts=partes.get("ts"), v1=partes.get("v1");
        if(ts==null || v1==null || !ts.matches("[0-9]{1,16}") || !v1.matches("[a-fA-F0-9]{64}")) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        String manifest="id:"+id.toLowerCase(Locale.ROOT)+";request-id:"+requestId+";ts:"+ts+";";
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        if(!MessageDigest.isEqual(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)),HexFormat.of().parseHex(v1))) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(body!=null && "order".equals(body.get("type"))) pagos.actualizar(id);
    }
}
