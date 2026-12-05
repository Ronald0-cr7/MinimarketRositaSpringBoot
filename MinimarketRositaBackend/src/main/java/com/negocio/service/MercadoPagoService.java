package com.negocio.service;

import java.util.Map;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class MercadoPagoService {
    private final RestClient http;

    public MercadoPagoService() {
        HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory peticiones = new JdkClientHttpRequestFactory(cliente);
        peticiones.setReadTimeout(Duration.ofSeconds(10));
        http = RestClient.builder().baseUrl("https://api.mercadopago.com/v1/orders")
                .requestFactory(peticiones).build();
    }
    @Value("${MP_ACCESS_TOKEN:}") private String token;
    @Value("${MP_AMBIENTE:Prueba}") private String ambiente;
    public String ambiente() {
        if (!java.util.Set.of("Prueba", "Produccion").contains(ambiente) || token.isBlank())
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Configurar Mercado Pago");
        return ambiente;
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> crear(Map<String,Object> datos, String clave) {
        ambiente();
        try {
            return http.post().header("Authorization","Bearer " + token.trim())
                .header("X-Idempotency-Key",clave).contentType(MediaType.APPLICATION_JSON)
                .body(datos).retrieve().requiredBody(Map.class);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo iniciar el pago en Mercado Pago", error);
        }
    }
    @SuppressWarnings("unchecked")
    public Map<String,Object> consultar(String id) {
        ambiente();
        validarId(id);
        try {
            return http.get().uri("/{id}",id).header("Authorization","Bearer " + token.trim()).retrieve().requiredBody(Map.class);
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No se pudo consultar el pago en Mercado Pago", error);
        }
    }

    public void cancelar(String id, String clave) {
        cambiarOrden(id, clave, "cancel");
    }

    public void reembolsar(String id, String clave) {
        cambiarOrden(id, clave, "refund");
    }

    private void cambiarOrden(String id, String clave, String accion) {
        ambiente();
        validarId(id);
        try {
            http.post().uri("/{id}/{accion}", id, accion).header("Authorization", "Bearer " + token.trim())
                    .header("X-Idempotency-Key", clave).contentType(MediaType.APPLICATION_JSON)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Mercado Pago no confirmó la operación", error);
        }
    }

    private void validarId(String id) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,150}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Identificador de pago inválido");
        }
    }
}
