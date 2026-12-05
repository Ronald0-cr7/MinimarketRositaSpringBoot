package com.negocio.dto;

public class LoginRequest {
	private String correo;
	private String password;
	public LoginRequest() {
		super();
	}
	public String getCorreo() {
		return correo;
	}
	public void setCorreo(String correo) {
		this.correo = correo;
	}
	public String getPassword() {
		return password;
	}
	public void setPassword(String password) {
		this.password = password;
	}
	
}
