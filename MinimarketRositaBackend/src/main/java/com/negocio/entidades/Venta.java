package com.negocio.entidades;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.*;

@Entity
@Table(name = "ventas", schema = "public")
public class Venta {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "pedido_id", unique = true)
    private UUID pedidoId;

    @Column(name = "registrado_por")
    private UUID registradoPor;

    @Column(nullable = false)
    private String origen;

    @Column(name = "metodo_pago", nullable = false)
    private String metodoPago;

    @Column(name = "tasa_igv", nullable = false)
    private BigDecimal tasaIgv;

    @Column(name = "total_productos", nullable = false)
    private BigDecimal totalProductos;

    @Column(name = "subtotal_sin_igv", nullable = false)
    private BigDecimal subtotalSinIgv;

    @Column(nullable = false)
    private BigDecimal igv;

    @Column(name = "costo_delivery", nullable = false)
    private BigDecimal costoDelivery = BigDecimal.ZERO;

    @Column(insertable = false, updatable = false)
    private BigDecimal total;

    @Column(name = "creado_en",
            insertable = false,
            updatable = false)
    private OffsetDateTime creadoEn;

    // CONSTRUCTOR VACIO

    public Venta() {
    }

    // GETTERS Y SETTERS

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getPedidoId() {
        return pedidoId;
    }

    public void setPedidoId(UUID pedidoId) {
        this.pedidoId = pedidoId;
    }

    public UUID getRegistradoPor() {
        return registradoPor;
    }

    public void setRegistradoPor(UUID registradoPor) {
        this.registradoPor = registradoPor;
    }

    public String getOrigen() {
        return origen;
    }

    public void setOrigen(String origen) {
        this.origen = origen;
    }

    public String getMetodoPago() {
        return metodoPago;
    }

    public void setMetodoPago(String metodoPago) {
        this.metodoPago = metodoPago;
    }

    public BigDecimal getTasaIgv() {
        return tasaIgv;
    }

    public void setTasaIgv(BigDecimal tasaIgv) {
        this.tasaIgv = tasaIgv;
    }

    public BigDecimal getTotalProductos() {
        return totalProductos;
    }

    public void setTotalProductos(BigDecimal totalProductos) {
        this.totalProductos = totalProductos;
    }

    public BigDecimal getSubtotalSinIgv() {
        return subtotalSinIgv;
    }

    public void setSubtotalSinIgv(BigDecimal subtotalSinIgv) {
        this.subtotalSinIgv = subtotalSinIgv;
    }

    public BigDecimal getIgv() {
        return igv;
    }

    public void setIgv(BigDecimal igv) {
        this.igv = igv;
    }

    public BigDecimal getCostoDelivery() {
        return costoDelivery;
    }

    public void setCostoDelivery(BigDecimal costoDelivery) {
        this.costoDelivery = costoDelivery;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public OffsetDateTime getCreadoEn() {
        return creadoEn;
    }
}