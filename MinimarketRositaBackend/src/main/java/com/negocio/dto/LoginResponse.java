
package com.negocio.dto;

public class LoginResponse {

    private boolean exitoso;
    private String mensaje;
    private String correo;
    private String rol;

    // Constructor vacio

    public LoginResponse() {
    }

    // Constructor con parametros

    public LoginResponse(boolean exitoso,
                         String mensaje,
                         String correo,
                         String rol) {

        this.exitoso = exitoso;
        this.mensaje = mensaje;
        this.correo = correo;
        this.rol = rol;
    }

    // Getters y Setters

    public boolean isExitoso() {
        return exitoso;
    }

    public void setExitoso(boolean exitoso) {
        this.exitoso = exitoso;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    public String getCorreo() {
        return correo;
    }

    public void setCorreo(String correo) {
        this.correo = correo;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }
}
