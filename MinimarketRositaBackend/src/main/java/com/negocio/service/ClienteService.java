package com.negocio.service;
import com.negocio.dto.*;
import com.negocio.entidades.Cliente;
import com.negocio.repository.ClienteRepository;
import java.util.*;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;
@Service
public class ClienteService {
 private final ClienteRepository repo;
 private final PasswordEncoder encoder;
 public ClienteService(ClienteRepository repo,PasswordEncoder encoder){this.repo=repo;this.encoder=encoder;}
 private String requerido(String s){if(s==null||s.isBlank())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Campos obligatorios");return s.trim();}
 @Transactional public ClienteResponse registrar(ClienteRequest d){
  String correo=requerido(d.correo()).toLowerCase(Locale.ROOT), telefono=requerido(d.telefono()), dni=requerido(d.dni());
  if(!correo.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||!telefono.matches("[0-9]{9}")||!dni.matches("[0-9]{8}")||d.password()==null||d.password().length()<8||d.password().getBytes(StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Datos o contraseña inválidos");
  if(repo.existsByCorreoIgnoreCase(correo)||repo.existsByDni(dni))throw new ResponseStatusException(HttpStatus.CONFLICT,"Cuenta ya registrada");
  Cliente c=new Cliente(); c.setNombres(requerido(d.nombres()));c.setApellidos(requerido(d.apellidos()));c.setCorreo(correo);c.setTelefono(telefono);c.setDni(dni);c.setPasswordHash(encoder.encode(d.password()));
  try{return ClienteResponse.desde(repo.saveAndFlush(c));}catch(DataIntegrityViolationException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"No se pudo registrar la cuenta");}
 }
 public Cliente activo(UUID id){return repo.findById(id).filter(c->Boolean.TRUE.equals(c.getActivo())).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Cuenta no disponible"));}
 public Cliente autenticar(LoginRequest d){
  if(d.getCorreo()==null||d.getPassword()==null||d.getPassword().getBytes(StandardCharsets.UTF_8).length>72)throw invalido();
  Cliente c=repo.findByCorreoIgnoreCaseAndActivoTrue(d.getCorreo().trim()).orElseThrow(this::invalido);
  if(!encoder.matches(d.getPassword(),c.getPasswordHash()))throw invalido();return c;
 }
 private ResponseStatusException invalido(){return new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Credenciales incorrectas");}
}
