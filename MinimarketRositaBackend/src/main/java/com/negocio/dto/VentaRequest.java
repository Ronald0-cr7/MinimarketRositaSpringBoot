package com.negocio.dto;

import java.util.List;

public class VentaRequest {

    private String metodoPago;
    private List<VentaDetalleRequest> detalles;

    public VentaRequest() {
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public List<VentaDetalleRequest> getDetalles() {
        return detalles;
    }

    public void setDetalles(List<VentaDetalleRequest> detalles) {
        this.detalles = detalles;
    }
}