package com.negocio.dto;
import java.util.UUID;
import com.negocio.entidades.Cliente;
public record ClienteResponse(UUID id,String nombres,String apellidos,String correo,String telefono,String dni) {
 public static ClienteResponse desde(Cliente c) { return new ClienteResponse(c.getId(),c.getNombres(),c.getApellidos(),c.getCorreo(),c.getTelefono(),c.getDni()); }
}