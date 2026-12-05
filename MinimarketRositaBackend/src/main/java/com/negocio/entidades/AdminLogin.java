package com.negocio.entidades;

import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "admin_login", schema = "public")
public class AdminLogin {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@Column(nullable = false)
	private String correo;
	   @JsonIgnore
	    @Column(name = "password_hash",
	            nullable = false,
	            columnDefinition = "text")
	private String passwordHash;
	   @Column(nullable = false)
	private Boolean activo = true;
	   public Long getId() {
		   return id;
	   }
	   public void setId(Long id) {
		   this.id = id;
	   }
	   public String getCorreo() {
		   return correo;
	   }
	   public void setCorreo(String correo) {
		   this.correo = correo;
	   }
	   public String getPasswordHash() {
		   return passwordHash;
	   }
	   public void setPasswordHash(String passwordHash) {
		   this.passwordHash = passwordHash;
	   }
	   public Boolean getActivo() {
		   return activo;
	   }
	   public void setActivo(Boolean activo) {
		   this.activo = activo;
	   }
	   
	   
	
}
