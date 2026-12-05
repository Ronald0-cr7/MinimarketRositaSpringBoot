package com.negocio.controller;

import com.negocio.entidades.AdminLogin;
import com.negocio.repository.AdminLoginRepository;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioAdminController {
    private final AdminLoginRepository usuarios;
    private final PasswordEncoder passwords;
    private final EntityManager entityManager;

    public UsuarioAdminController(AdminLoginRepository usuarios, PasswordEncoder passwords, EntityManager entityManager) {
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.entityManager = entityManager;
    }

    public record UsuarioRequest(String correo, String password, Boolean activo) {}
    public record UsuarioResponse(Long id, String correo, boolean activo) {
        static UsuarioResponse desde(AdminLogin usuario) {
            return new UsuarioResponse(usuario.getId(), usuario.getCorreo(), Boolean.TRUE.equals(usuario.getActivo()));
        }
    }

    @GetMapping
    public List<UsuarioResponse> listar() {
        return usuarios.findAll(Sort.by("correo")).stream().map(UsuarioResponse::desde).toList();
    }

    @GetMapping("/{id}")
    public UsuarioResponse consultar(@PathVariable("id") Long id) {
        return UsuarioResponse.desde(buscar(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public UsuarioResponse crear(@RequestBody UsuarioRequest datos) {
        bloquearEscrituras();
        var usuario = new AdminLogin();
        aplicar(usuario, datos, true);
        return UsuarioResponse.desde(usuarios.saveAndFlush(usuario));
    }

    @PutMapping("/{id}")
    @Transactional
    public UsuarioResponse actualizar(@PathVariable("id") Long id, @RequestBody UsuarioRequest datos,
            Authentication autenticacion) {
        bloquearEscrituras();
        AdminLogin usuario = buscar(id);
        if (usuario.getCorreo().equalsIgnoreCase(autenticacion.getName()) && Boolean.FALSE.equals(datos.activo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes desactivar tu propia cuenta");
        }
        aplicar(usuario, datos, false);
        return UsuarioResponse.desde(usuario);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void eliminar(@PathVariable("id") Long id, Authentication autenticacion) {
        bloquearEscrituras();
        AdminLogin usuario = buscar(id);
        if (usuario.getCorreo().equalsIgnoreCase(autenticacion.getName())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes eliminar tu propia cuenta");
        }
        try {
            usuarios.delete(usuario);
            usuarios.flush();
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cuenta tiene registros asociados. Puedes desactivarla.", error);
        }
    }

    private AdminLogin buscar(Long id) {
        return usuarios.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta no encontrada"));
    }

    private void bloquearEscrituras() {
        entityManager.createNativeQuery("LOCK TABLE public.admin_login IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
    }

    private void aplicar(AdminLogin usuario, UsuarioRequest datos, boolean nueva) {
        String correo = datos.correo() == null ? "" : datos.correo().trim().toLowerCase(Locale.ROOT);
        if (!correo.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || correo.length() > 254 || datos.activo() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correo o estado inválido");
        }
        if (usuarios.findByCorreoIgnoreCase(correo).filter(otro -> !otro.getId().equals(usuario.getId())).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo ya está registrado");
        }
        String password = datos.password();
        if (nueva || password != null) {
            if (password == null || password.isBlank() || password.length() < 8
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usa al menos 8 caracteres y hasta 72 bytes");
            }
            usuario.setPasswordHash(passwords.encode(password));
        }
        usuario.setCorreo(correo);
        usuario.setActivo(datos.activo());
    }
}
