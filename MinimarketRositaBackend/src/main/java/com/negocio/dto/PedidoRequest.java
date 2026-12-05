package com.negocio.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class PedidoRequest {

    private String nombreContacto;
    private String telefonoContacto;
    private String tipoEntrega;
    private String direccionEntrega;
    private BigDecimal latitud;
    private BigDecimal longitud;
    private String metodoPago;
    private String correoPago;
    private String observaciones;
    private UUID carritoId;

    private List<PedidoDetalleRequest> detalles;

    // CONSTRUCTOR VACÍO

    public PedidoRequest() {
    }

    // GETTERS Y SETTERS

    public String getNombreContacto() {
        return nombreContacto;
    }

    public void setNombreContacto(String nombreContacto) {
        this.nombreContacto = nombreContacto;
    }

    public String getTelefonoContacto() {
        return telefonoContacto;
    }

    public void setTelefonoContacto(String telefonoContacto) {
        this.telefonoContacto = telefonoContacto;
    }

    public String getTipoEntrega() {
        return tipoEntrega;
    }

    public void setTipoEntrega(String tipoEntrega) {
        this.tipoEntrega = tipoEntrega;
    }

    public String getDireccionEntrega() {
        return direccionEntrega;
    }

    public void setDireccionEntrega(String direccionEntrega) {
        this.direccionEntrega = direccionEntrega;
    }

    public BigDecimal getLatitud() {
        return latitud;
    }

    public void setLatitud(BigDecimal latitud) {
        this.latitud = latitud;
    }

    public BigDecimal getLongitud() {
        return longitud;
    }

    public void setLongitud(BigDecimal longitud) {
        this.longitud = longitud;
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public String getCorreoPago() {
        return correoPago;
    }

    public void setCorreoPago(String correoPago) {
        this.correoPago = correoPago;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public void setObservaciones(String observaciones) {
        this.observaciones = observaciones;
    }

    public UUID getCarritoId() {
        return carritoId;
    }

    public void setCarritoId(UUID carritoId) {
        this.carritoId = carritoId;
    }

    public List<PedidoDetalleRequest> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<PedidoDetalleRequest> detalles) {
        this.detalles = detalles;
    }
}
