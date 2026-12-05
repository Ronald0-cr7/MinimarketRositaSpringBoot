package com.negocio.dto;
import java.math.BigDecimal;
public record TiendaRequest(String nombre, String direccion, String maps,
    String whatsapp, String imagen, BigDecimal costoDelivery, BigDecimal tasaIgv) {}
