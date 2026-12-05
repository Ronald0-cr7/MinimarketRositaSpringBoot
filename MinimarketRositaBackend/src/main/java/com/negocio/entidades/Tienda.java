package com.negocio.entidades;
import jakarta.persistence.*;
import java.math.BigDecimal;
@Entity
@Table(name="tienda", schema="public")
public class Tienda {
    @Id
    private Integer id;
    private String nombre;
    private String direccion;
    private String maps;
    private String whatsapp;
    private String imagen;
    @Column(name="costo_delivery")
    private BigDecimal costoDelivery;
    @Column(name="tasa_igv")
    private BigDecimal tasaIgv;
    public Integer getId() { return id; }
    public void setId(Integer valor) { this.id=valor; }
    public String getNombre() { return nombre; }
    public void setNombre(String valor) { this.nombre=valor; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String valor) { this.direccion=valor; }
    public String getMaps() { return maps; }
    public void setMaps(String valor) { this.maps=valor; }
    public String getWhatsapp() { return whatsapp; }
    public void setWhatsapp(String valor) { this.whatsapp=valor; }
    public String getImagen() { return imagen; }
    public void setImagen(String valor) { this.imagen=valor; }
    public BigDecimal getCostoDelivery() { return costoDelivery; }
    public void setCostoDelivery(BigDecimal valor) { this.costoDelivery=valor; }
    public BigDecimal getTasaIgv() { return tasaIgv; }
    public void setTasaIgv(BigDecimal valor) { this.tasaIgv=valor; }
}
