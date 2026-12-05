package com.negocio.entidades;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.UUID;
import java.time.OffsetDateTime;
@Entity @Table(name="clientes",schema="public")
public class Cliente {
    @Id @GeneratedValue(strategy=GenerationType.UUID)
    private UUID id;
    @Column(nullable=false)
    private String nombres;
    @Column(nullable=false)
    private String apellidos;
    @Column(nullable=false,unique=true)
    private String correo;
    
    private String telefono;
    
    private String dni;
    @Column(name="password_hash",nullable=false) @JsonIgnore
    private String passwordHash;
    @Column(nullable=false)
    private Boolean activo = true;
    @Column(name="creado_en",insertable=false,updatable=false)
    private OffsetDateTime creadoEn;
    public UUID getId() { return id; }
    public void setId(UUID valor) { this.id=valor; }
    public String getNombres() { return nombres; }
    public void setNombres(String valor) { this.nombres=valor; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String valor) { this.apellidos=valor; }
    public String getCorreo() { return correo; }
    public void setCorreo(String valor) { this.correo=valor; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String valor) { this.telefono=valor; }
    public String getDni() { return dni; }
    public void setDni(String valor) { this.dni=valor; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String valor) { this.passwordHash=valor; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean valor) { this.activo=valor; }
    public OffsetDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(OffsetDateTime valor) { this.creadoEn=valor; }
}